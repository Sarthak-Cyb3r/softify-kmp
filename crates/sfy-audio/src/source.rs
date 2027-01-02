//! Seekable HTTP Range byte source with bounded read-ahead, backoff retry,
//! and transparent URL refresh on 403/410/expiry.

use std::collections::VecDeque;
use std::io::{Read, Seek, SeekFrom};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{self, Receiver};
use std::sync::{Arc, Mutex, OnceLock};
use std::time::Duration;
use symphonia::core::io::MediaSource;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum FetchError {
    ExpiredOrForbidden(u16),
    Transient(String),
    Fatal(String),
}

pub trait RangeFetcher: Send + Sync {
    fn content_length(
        &self,
        url: &str,
        headers: &[(String, String)],
    ) -> Result<Option<u64>, FetchError>;
    fn fetch_range(
        &self,
        url: &str,
        headers: &[(String, String)],
        start: u64,
        end_inclusive: u64,
    ) -> Result<Vec<u8>, FetchError>;
}

pub type UrlRefresher =
    Arc<dyn Fn() -> Result<(String, Vec<(String, String)>), String> + Send + Sync>;

pub struct ReqwestRangeFetcher {
    client: OnceLock<reqwest::blocking::Client>,
}

impl Default for ReqwestRangeFetcher {
    fn default() -> Self {
        Self::new()
    }
}

impl ReqwestRangeFetcher {
    pub fn new() -> Self {
        Self {
            client: OnceLock::new(),
        }
    }

    fn client(&self) -> &reqwest::blocking::Client {
        self.client.get_or_init(|| {
            reqwest::blocking::Client::builder()
                .user_agent("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36")
                .pool_idle_timeout(Duration::from_secs(20))
                .tcp_keepalive(Duration::from_secs(10))
                .connect_timeout(Duration::from_secs(8))
                .timeout(Duration::from_secs(30))
                .build()
                .expect("blocking reqwest client")
        })
    }
}

impl RangeFetcher for ReqwestRangeFetcher {
    fn content_length(
        &self,
        url: &str,
        headers: &[(String, String)],
    ) -> Result<Option<u64>, FetchError> {
        let mut req = self.client().head(url);
        for (k, v) in headers {
            req = req.header(k, v);
        }
        if let Ok(resp) = req.send() {
            if resp.status().is_success() {
                let len = resp
                    .headers()
                    .get(reqwest::header::CONTENT_LENGTH)
                    .and_then(|v| v.to_str().ok())
                    .and_then(|s| s.parse::<u64>().ok());
                if len.is_some() {
                    return Ok(len);
                }
            }
        }

        // Many CDNs (e.g. googlevideo.com) reject HEAD with 403/405; probe via 1-byte Range GET.
        let mut get_req = self
            .client()
            .get(url)
            .header(reqwest::header::RANGE, "bytes=0-0");
        for (k, v) in headers {
            get_req = get_req.header(k, v);
        }
        let resp = get_req
            .send()
            .map_err(|e| FetchError::Transient(e.to_string()))?;
        let code = resp.status().as_u16();
        if code == 403 || code == 410 {
            return Err(FetchError::ExpiredOrForbidden(code));
        }
        if !resp.status().is_success() {
            return Err(FetchError::Transient(format!("Range probe HTTP {code}")));
        }
        if let Some(total) = resp
            .headers()
            .get(reqwest::header::CONTENT_RANGE)
            .and_then(|v| v.to_str().ok())
            .and_then(|cr| cr.rsplit('/').next())
            .and_then(|s| s.trim().parse::<u64>().ok())
        {
            return Ok(Some(total));
        }
        let len = resp
            .headers()
            .get(reqwest::header::CONTENT_LENGTH)
            .and_then(|v| v.to_str().ok())
            .and_then(|s| s.parse::<u64>().ok());
        Ok(len)
    }

    fn fetch_range(
        &self,
        url: &str,
        headers: &[(String, String)],
        start: u64,
        end_inclusive: u64,
    ) -> Result<Vec<u8>, FetchError> {
        // Respect caller-provided User-Agent (crucial for googlevideo.com VISIONOS/ANDROID/IOS URLs)
        // and send Range header cleanly without duplicate conflicting UA headers.
        let mut req = self.client().get(url).header(
            reqwest::header::RANGE,
            format!("bytes={start}-{end_inclusive}"),
        );
        for (k, v) in headers {
            if k.eq_ignore_ascii_case("user-agent") {
                req = req.header(reqwest::header::USER_AGENT, v);
            } else {
                req = req.header(k, v);
            }
        }
        let resp = req
            .send()
            .map_err(|e| FetchError::Transient(e.to_string()))?;
        let code = resp.status().as_u16();
        if code == 403 || code == 410 {
            return Err(FetchError::ExpiredOrForbidden(code));
        }
        if code == 429 {
            let retry_ms = resp
                .headers()
                .get(reqwest::header::RETRY_AFTER)
                .and_then(|v| v.to_str().ok())
                .and_then(|s| s.trim().parse::<u64>().ok())
                .map(|secs| (secs * 1000).clamp(250, 4_000))
                .unwrap_or(650);
            std::thread::sleep(Duration::from_millis(retry_ms));
            return Err(FetchError::Transient(format!("GET HTTP 429 (slept {retry_ms}ms)")));
        }
        if code >= 500 {
            return Err(FetchError::Transient(format!("GET HTTP {code}")));
        }
        if code == 416 {
            return Ok(Vec::new());
        }
        if code != 200 && code != 206 {
            return Err(FetchError::Fatal(format!("GET HTTP {code}")));
        }
        let bytes = resp
            .bytes()
            .map(|b| b.to_vec())
            .map_err(|e| FetchError::Transient(e.to_string()))?;
        if code == 200 && start > 0 {
            let offset = start as usize;
            if offset >= bytes.len() {
                return Ok(Vec::new());
            }
            return Ok(bytes[offset..].to_vec());
        }
        Ok(bytes)
    }
}

/// Seekable `MediaSource` backed by a `RangeFetcher` with bounded read-ahead cache,
/// retry backoff, and transparent stream URL refresh.
pub struct RecoverableRangeSource {
    fetcher: Arc<dyn RangeFetcher>,
    url: String,
    headers: Vec<(String, String)>,
    refresher: Option<UrlRefresher>,
    pos: u64,
    total_len: Option<u64>,
    chunk_size: usize,
    max_retries: usize,
    cache_start: u64,
    cache_buf: Vec<u8>,
    ahead_queue: VecDeque<(u64, Arc<AtomicBool>, Mutex<Receiver<Result<Vec<u8>, FetchError>>>)>,
    pub refresh_count: usize,
    pub retry_count: usize,
}

const PREFETCH_DEPTH: usize = 2;

impl RecoverableRangeSource {
    pub fn open(
        fetcher: Arc<dyn RangeFetcher>,
        url: String,
        headers: Vec<(String, String)>,
        refresher: Option<UrlRefresher>,
    ) -> Result<Self, std::io::Error> {
        let mut src = Self {
            fetcher,
            url,
            headers,
            refresher,
            pos: 0,
            total_len: None,
            // 512 KiB chunks with 2-chunk retrying read-ahead prevent mid-song stalls & CDN 429 throttling.
            chunk_size: 512 * 1024,
            max_retries: 6,
            cache_start: 0,
            cache_buf: Vec::new(),
            ahead_queue: VecDeque::new(),
            refresh_count: 0,
            retry_count: 0,
        };
        src.probe_length()?;
        Ok(src)
    }

    fn clear_prefetch(&mut self) {
        for (_, cancel, _) in self.ahead_queue.drain(..) {
            cancel.store(true, Ordering::Relaxed);
        }
    }

    fn ensure_prefetch_from(&mut self, next_offset: u64) {
        let cs = self.chunk_size as u64;
        // Drop stale prefetches that are strictly before next_offset.
        while let Some((s, _, _)) = self.ahead_queue.front() {
            if *s < next_offset {
                if let Some((_, cancel, _)) = self.ahead_queue.pop_front() {
                    cancel.store(true, Ordering::Relaxed);
                }
            } else {
                break;
            }
        }
        // Only keep sequential upcoming chunks aligned to chunk_size boundaries from next_offset.
        let mut cursor = match self.ahead_queue.back() {
            Some((last_start, _, _)) if *last_start >= next_offset => last_start + cs,
            _ => {
                self.clear_prefetch();
                next_offset
            }
        };
        while self.ahead_queue.len() < PREFETCH_DEPTH {
            if let Some(len) = self.total_len {
                if cursor >= len {
                    break;
                }
            }
            let end = match self.total_len {
                Some(len) => (cursor + cs - 1).min(len - 1),
                None => cursor + cs - 1,
            };
            let fetcher = self.fetcher.clone();
            let url = self.url.clone();
            let headers = self.headers.clone();
            let cancel = Arc::new(AtomicBool::new(false));
            let cancel_t = cancel.clone();
            let (tx, rx) = mpsc::channel();
            std::thread::spawn(move || {
                let mut last_err = FetchError::Transient("prefetch aborted".into());
                for attempt in 0..=3 {
                    if cancel_t.load(Ordering::Relaxed) {
                        return;
                    }
                    let mut req_headers = headers.clone();
                    if attempt >= 1 {
                        req_headers.retain(|(k, _)| !k.eq_ignore_ascii_case("connection"));
                        req_headers.push(("Connection".into(), "close".into()));
                    }
                    match fetcher.fetch_range(&url, &req_headers, cursor, end) {
                        Ok(bytes) if !bytes.is_empty() => {
                            let _ = tx.send(Ok(bytes));
                            return;
                        }
                        Ok(_) => {
                            last_err = FetchError::Transient("empty prefetch chunk".into());
                        }
                        Err(FetchError::ExpiredOrForbidden(c)) => {
                            // Let foreground fill_cache_at refresh URL immediately.
                            let _ = tx.send(Err(FetchError::ExpiredOrForbidden(c)));
                            return;
                        }
                        Err(e) => {
                            last_err = e;
                        }
                    }
                    if attempt < 3 {
                        for _ in 0..((150u64 * (1 << attempt)) / 25) {
                            if cancel_t.load(Ordering::Relaxed) {
                                return;
                            }
                            std::thread::sleep(Duration::from_millis(25));
                        }
                    }
                }
                let _ = tx.send(Err(last_err));
            });
            self.ahead_queue.push_back((cursor, cancel, Mutex::new(rx)));
            cursor += cs;
        }
    }

    fn probe_length(&mut self) -> Result<(), std::io::Error> {
        let mut refreshes = 0usize;
        for attempt in 0..=self.max_retries {
            match self.fetcher.content_length(&self.url, &self.headers) {
                Ok(len) => {
                    self.total_len = len;
                    return Ok(());
                }
                Err(FetchError::ExpiredOrForbidden(_)) if refreshes < 3 && self.try_refresh() => {
                    refreshes += 1;
                    continue;
                }
                Err(FetchError::Transient(_)) if attempt < self.max_retries => {
                    self.retry_count += 1;
                    std::thread::sleep(Duration::from_millis(100 * (1 << attempt)));
                }
                Err(e) => return Err(std::io::Error::other(format!("{e:?}"))),
            }
        }
        Err(std::io::Error::other("exhausted HEAD retries"))
    }

    fn try_refresh(&mut self) -> bool {
        let Some(ref refresher) = self.refresher else {
            return false;
        };
        match refresher() {
            Ok((new_url, new_headers)) => {
                self.url = new_url;
                self.headers = new_headers;
                self.clear_prefetch();
                self.refresh_count += 1;
                true
            }
            Err(_) => false,
        }
    }

    fn fill_cache_at(&mut self, offset: u64) -> Result<usize, std::io::Error> {
        if let Some(len) = self.total_len {
            if offset >= len {
                return Ok(0);
            }
        }

        // Fast path: consume retrying background-prefetched chunk when crossing a boundary.
        while let Some((ahead_start, cancel, rx)) = self.ahead_queue.pop_front() {
            if ahead_start < offset {
                cancel.store(true, Ordering::Relaxed);
                continue;
            }
            if ahead_start == offset {
                if let Ok(guard) = rx.lock() {
                    match guard.recv() {
                        Ok(Ok(bytes)) if !bytes.is_empty() => {
                            let n = bytes.len();
                            self.cache_start = offset;
                            self.cache_buf = bytes;
                            self.ensure_prefetch_from(offset + n as u64);
                            return Ok(n);
                        }
                        Ok(Err(FetchError::ExpiredOrForbidden(_))) => {
                            // URL expired mid-stream: clear stale queue and refresh synchronously below.
                            self.clear_prefetch();
                            break;
                        }
                        _ => break,
                    }
                }
            } else {
                // Non-sequential seek: cancel and discard mismatched queue.
                cancel.store(true, Ordering::Relaxed);
                self.clear_prefetch();
                break;
            }
        }

        let end = match self.total_len {
            Some(len) => (offset + self.chunk_size as u64 - 1).min(len - 1),
            None => offset + self.chunk_size as u64 - 1,
        };

        let mut refreshes = 0usize;
        let mut transient_403_retried = false;
        for attempt in 0..=self.max_retries {
            // Force a fresh socket on retries so a dead pooled keep-alive connection never stalls.
            let mut req_headers = self.headers.clone();
            if attempt >= 1 {
                req_headers.retain(|(k, _)| !k.eq_ignore_ascii_case("connection"));
                req_headers.push(("Connection".into(), "close".into()));
            }
            match self
                .fetcher
                .fetch_range(&self.url, &req_headers, offset, end)
            {
                Ok(bytes) => {
                    let n = bytes.len();
                    if n == 0 && self.total_len.is_some_and(|len| offset < len) {
                        if attempt < self.max_retries {
                            self.retry_count += 1;
                            if refreshes < 3 {
                                let _ = self.try_refresh();
                                refreshes += 1;
                            }
                            std::thread::sleep(Duration::from_millis(120 * (1 << attempt)));
                            continue;
                        }
                        return Err(std::io::Error::new(
                            std::io::ErrorKind::UnexpectedEof,
                            "range returned empty before end of stream",
                        ));
                    }
                    self.cache_start = offset;
                    self.cache_buf = bytes;
                    self.ensure_prefetch_from(offset + n as u64);
                    return Ok(n);
                }
                Err(FetchError::ExpiredOrForbidden(_)) if refreshes < 3 && self.try_refresh() => {
                    refreshes += 1;
                    continue;
                }
                Err(FetchError::ExpiredOrForbidden(_))
                    if !transient_403_retried && attempt < self.max_retries =>
                {
                    transient_403_retried = true;
                    self.retry_count += 1;
                    std::thread::sleep(Duration::from_millis(150));
                    continue;
                }
                Err(FetchError::Transient(_)) if attempt < self.max_retries => {
                    self.retry_count += 1;
                    std::thread::sleep(Duration::from_millis(100 * (1 << attempt)));
                }
                Err(e) => return Err(std::io::Error::other(format!("{e:?}"))),
            }
        }
        Err(std::io::Error::other("exhausted range retries"))
    }
}

impl Read for RecoverableRangeSource {
    fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
        if buf.is_empty() {
            return Ok(0);
        }
        if let Some(len) = self.total_len {
            if self.pos >= len {
                return Ok(0);
            }
        }

        let cache_end = self.cache_start + self.cache_buf.len() as u64;
        if self.pos < self.cache_start || self.pos >= cache_end {
            let fetched = self.fill_cache_at(self.pos)?;
            if fetched == 0 {
                return Ok(0);
            }
        }

        let in_cache = (self.pos - self.cache_start) as usize;
        let available = self.cache_buf.len() - in_cache;
        let to_copy = available.min(buf.len());
        buf[..to_copy].copy_from_slice(&self.cache_buf[in_cache..in_cache + to_copy]);
        self.pos += to_copy as u64;
        Ok(to_copy)
    }
}

impl Seek for RecoverableRangeSource {
    fn seek(&mut self, pos: SeekFrom) -> std::io::Result<u64> {
        let next = match pos {
            SeekFrom::Start(p) => p as i64,
            SeekFrom::Current(d) => self.pos as i64 + d,
            SeekFrom::End(d) => {
                let len = self.total_len.ok_or_else(|| {
                    std::io::Error::new(std::io::ErrorKind::Unsupported, "unknown length")
                })?;
                len as i64 + d
            }
        };
        if next < 0 {
            return Err(std::io::Error::new(
                std::io::ErrorKind::InvalidInput,
                "negative seek",
            ));
        }
        self.pos = next as u64;
        Ok(self.pos)
    }
}

impl MediaSource for RecoverableRangeSource {
    fn is_seekable(&self) -> bool {
        self.total_len.is_some()
    }

    fn byte_len(&self) -> Option<u64> {
        self.total_len
    }
}
