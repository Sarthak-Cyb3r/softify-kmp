use sfy_audio::source::{FetchError, RangeFetcher};
use sfy_audio::{EngineCommand, EngineHandle, FakeSink, PlaybackStatus, SinkFactory};
use sfy_domain::{BitrateSource, Codec, Container, StreamCandidate};
use std::sync::{Arc, Mutex};
use std::time::Duration;

fn make_sine_wav(duration_secs: usize, sample_rate: u32) -> Vec<u8> {
    let channels: u16 = 2;
    let bits: u16 = 16;
    let num_frames = sample_rate as usize * duration_secs;
    let data_bytes = (num_frames * channels as usize * 2) as u32;
    let mut buf = Vec::with_capacity(44 + data_bytes as usize);
    buf.extend_from_slice(b"RIFF");
    buf.extend_from_slice(&(36 + data_bytes).to_le_bytes());
    buf.extend_from_slice(b"WAVEfmt ");
    buf.extend_from_slice(&16u32.to_le_bytes());
    buf.extend_from_slice(&1u16.to_le_bytes());
    buf.extend_from_slice(&channels.to_le_bytes());
    buf.extend_from_slice(&sample_rate.to_le_bytes());
    let byte_rate = sample_rate * channels as u32 * (bits / 8) as u32;
    buf.extend_from_slice(&byte_rate.to_le_bytes());
    buf.extend_from_slice(&(channels * (bits / 8)).to_le_bytes());
    buf.extend_from_slice(&bits.to_le_bytes());
    buf.extend_from_slice(b"data");
    buf.extend_from_slice(&data_bytes.to_le_bytes());
    for i in 0..num_frames {
        let t = i as f32 / sample_rate as f32;
        let sample = ((2.0 * std::f32::consts::PI * 440.0 * t).sin() * 12000.0) as i16;
        buf.extend_from_slice(&sample.to_le_bytes());
        buf.extend_from_slice(&sample.to_le_bytes());
    }
    buf
}

struct SelectiveFetcher {
    valid_wav: Vec<u8>,
}

impl RangeFetcher for SelectiveFetcher {
    fn content_length(
        &self,
        url: &str,
        _headers: &[(String, String)],
    ) -> Result<Option<u64>, FetchError> {
        if url.contains("dead") {
            return Err(FetchError::Fatal("404 not found".into()));
        }
        Ok(Some(self.valid_wav.len() as u64))
    }

    fn fetch_range(
        &self,
        url: &str,
        _headers: &[(String, String)],
        start: u64,
        end_inclusive: u64,
    ) -> Result<Vec<u8>, FetchError> {
        if url.contains("dead") {
            return Err(FetchError::Fatal("404 not found".into()));
        }
        let s = start as usize;
        if s >= self.valid_wav.len() {
            return Ok(Vec::new());
        }
        let e = (end_inclusive as usize + 1).min(self.valid_wav.len());
        Ok(self.valid_wav[s..e].to_vec())
    }
}

fn wav_candidate(url: &str) -> StreamCandidate {
    StreamCandidate {
        url: url.into(),
        expires_at_unix: None,
        codec: Codec::Pcm,
        container: Container::Wav,
        bitrate_kbps: Some(1536),
        bitrate_source: BitrateSource::Measured,
        sample_rate_hz: Some(48_000),
        bit_depth: Some(16),
        headers: vec![],
        needs_refresh: false,
    }
}

#[tokio::test]
async fn crossmix_does_not_bump_track_seq_when_next_track_fails() {
    let fetcher = Arc::new(SelectiveFetcher {
        valid_wav: make_sine_wav(1, 48_000),
    });
    let captured = Arc::new(Mutex::new(Vec::<f32>::new()));
    let cap_clone = captured.clone();
    let sink_factory: SinkFactory = Arc::new(move || {
        let mut s = FakeSink::new(48_000, 2);
        s.captured = cap_clone.clone();
        Ok(Box::new(s))
    });

    let engine = EngineHandle::spawn(fetcher, sink_factory);
    engine.set_mix_config(true, 400);

    engine
        .send(EngineCommand::LoadAndPlay {
            candidate: wav_candidate("https://test.invalid/good.wav"),
            duration_ms: Some(1000),
            refresher: None,
        })
        .await;
    engine
        .send(EngineCommand::QueueNext {
            candidate: wav_candidate("https://test.invalid/dead.wav"),
            duration_ms: Some(1000),
            refresher: None,
        })
        .await;

    let mut rx = engine.snapshots.clone();
    let mut seqs = Vec::new();
    let deadline = tokio::time::Instant::now() + Duration::from_secs(4);
    while tokio::time::Instant::now() < deadline {
        if tokio::time::timeout(Duration::from_millis(200), rx.changed())
            .await
            .is_ok()
        {
            let snap = rx.borrow().clone();
            if seqs.last().copied() != Some(snap.track_seq) {
                seqs.push(snap.track_seq);
            }
            if snap.status == PlaybackStatus::Stopped {
                break;
            }
        }
    }

    assert!(
        !captured.lock().unwrap().is_empty(),
        "good track must have produced audio"
    );
    assert!(
        seqs.len() <= 1,
        "dead incoming track must NEVER bump track_seq; saw seqs={seqs:?}"
    );
}

#[tokio::test]
async fn clear_next_prevents_auto_advance() {
    let fetcher = Arc::new(SelectiveFetcher {
        valid_wav: make_sine_wav(1, 48_000),
    });
    let captured = Arc::new(Mutex::new(Vec::<f32>::new()));
    let cap_clone = captured.clone();
    let sink_factory: SinkFactory = Arc::new(move || {
        let mut s = FakeSink::new(48_000, 2);
        s.captured = cap_clone.clone();
        Ok(Box::new(s))
    });

    let engine = EngineHandle::spawn(fetcher, sink_factory);
    engine.set_mix_config(true, 0);

    engine
        .send(EngineCommand::LoadAndPlay {
            candidate: wav_candidate("https://test.invalid/t1.wav"),
            duration_ms: Some(1000),
            refresher: None,
        })
        .await;
    engine
        .send(EngineCommand::QueueNext {
            candidate: wav_candidate("https://test.invalid/t2.wav"),
            duration_ms: Some(1000),
            refresher: None,
        })
        .await;
    engine.send(EngineCommand::ClearNext).await;

    let mut rx = engine.snapshots.clone();
    let mut seqs = Vec::new();
    let deadline = tokio::time::Instant::now() + Duration::from_secs(4);
    while tokio::time::Instant::now() < deadline {
        if tokio::time::timeout(Duration::from_millis(200), rx.changed())
            .await
            .is_ok()
        {
            let snap = rx.borrow().clone();
            if seqs.last().copied() != Some(snap.track_seq) {
                seqs.push(snap.track_seq);
            }
            if snap.status == PlaybackStatus::Stopped {
                break;
            }
        }
    }

    assert!(
        seqs.len() <= 1,
        "ClearNext must prevent auto-advance to t2; saw seqs={seqs:?}"
    );
}

fn make_two_segment_wav(
    sample_rate: u32,
    seg1_secs: f32,
    seg1_freq: f32,
    seg1_amp: f32,
    seg2_secs: f32,
    seg2_freq: f32,
    seg2_amp: f32,
) -> Vec<u8> {
    let channels: u16 = 2;
    let bits: u16 = 16;
    let f1 = (sample_rate as f32 * seg1_secs) as usize;
    let f2 = (sample_rate as f32 * seg2_secs) as usize;
    let num_frames = f1 + f2;
    let data_bytes = (num_frames * channels as usize * 2) as u32;
    let mut buf = Vec::with_capacity(44 + data_bytes as usize);
    buf.extend_from_slice(b"RIFF");
    buf.extend_from_slice(&(36 + data_bytes).to_le_bytes());
    buf.extend_from_slice(b"WAVEfmt ");
    buf.extend_from_slice(&16u32.to_le_bytes());
    buf.extend_from_slice(&1u16.to_le_bytes());
    buf.extend_from_slice(&channels.to_le_bytes());
    buf.extend_from_slice(&sample_rate.to_le_bytes());
    let byte_rate = sample_rate * channels as u32 * (bits / 8) as u32;
    buf.extend_from_slice(&byte_rate.to_le_bytes());
    buf.extend_from_slice(&(channels * (bits / 8)).to_le_bytes());
    buf.extend_from_slice(&bits.to_le_bytes());
    buf.extend_from_slice(b"data");
    buf.extend_from_slice(&data_bytes.to_le_bytes());
    for i in 0..num_frames {
        let t = i as f32 / sample_rate as f32;
        let (freq, amp) = if i < f1 {
            (seg1_freq, seg1_amp)
        } else {
            (seg2_freq, seg2_amp)
        };
        let s = ((2.0 * std::f32::consts::PI * freq * t).sin() * amp * 32767.0) as i16;
        buf.extend_from_slice(&s.to_le_bytes());
        buf.extend_from_slice(&s.to_le_bytes());
    }
    buf
}

fn goertzel_mag(mono: &[f32], sample_rate: f32, target_hz: f32) -> f32 {
    let n = mono.len();
    if n == 0 {
        return 0.0;
    }
    let k = (n as f32 * target_hz / sample_rate).round();
    let omega = 2.0 * std::f32::consts::PI * k / n as f32;
    let coeff = 2.0 * omega.cos();
    let mut s1 = 0.0f32;
    let mut s2 = 0.0f32;
    for &x in mono {
        let s0 = x + coeff * s1 - s2;
        s2 = s1;
        s1 = s0;
    }
    let power = s1 * s1 + s2 * s2 - coeff * s1 * s2;
    power.max(0.0).sqrt() / (n as f32 * 0.5)
}

struct MultiTrackFetcher {
    tracks: Vec<(&'static str, Vec<u8>)>,
}

impl RangeFetcher for MultiTrackFetcher {
    fn content_length(
        &self,
        url: &str,
        _headers: &[(String, String)],
    ) -> Result<Option<u64>, FetchError> {
        for (needle, bytes) in &self.tracks {
            if url.contains(needle) {
                return Ok(Some(bytes.len() as u64));
            }
        }
        Err(FetchError::Fatal("404".into()))
    }

    fn fetch_range(
        &self,
        url: &str,
        _headers: &[(String, String)],
        start: u64,
        end_inclusive: u64,
    ) -> Result<Vec<u8>, FetchError> {
        for (needle, bytes) in &self.tracks {
            if url.contains(needle) {
                let s = start as usize;
                if s >= bytes.len() {
                    return Ok(Vec::new());
                }
                let e = (end_inclusive as usize + 1).min(bytes.len());
                return Ok(bytes[s..e].to_vec());
            }
        }
        Err(FetchError::Fatal("404".into()))
    }
}

#[tokio::test]
async fn eof_with_unflushed_crossfade_tail_stops_cleanly_without_error() {
    // 25s track (triggers dur_ms > 20_000 guard) with 10s crossfade enabled and NO next track.
    // Previously tail_buf held 10s un-pushed samples at EOF, falsely emitting Error and looping!
    let wav = make_sine_wav(25, 48_000);
    let fetcher = Arc::new(SelectiveFetcher { valid_wav: wav });
    let captured = Arc::new(Mutex::new(Vec::<f32>::new()));
    let cap_clone = captured.clone();
    let sink_factory: SinkFactory = Arc::new(move || {
        let mut s = FakeSink::new(48_000, 2);
        s.captured = cap_clone.clone();
        Ok(Box::new(s))
    });

    let engine = EngineHandle::spawn(fetcher, sink_factory);
    engine.set_mix_config(true, 10_000);
    engine
        .send(EngineCommand::LoadAndPlay {
            candidate: wav_candidate("https://test.invalid/long.wav"),
            duration_ms: Some(25_000),
            refresher: None,
        })
        .await;

    let mut rx = engine.snapshots.clone();
    let mut final_snap = rx.borrow().clone();
    let deadline = tokio::time::Instant::now() + Duration::from_secs(12);
    while tokio::time::Instant::now() < deadline {
        if tokio::time::timeout(Duration::from_millis(200), rx.changed())
            .await
            .is_ok()
        {
            final_snap = rx.borrow().clone();
            if final_snap.status == PlaybackStatus::Stopped
                || final_snap.status == PlaybackStatus::Error
            {
                break;
            }
        }
    }

    assert_eq!(
        final_snap.status,
        PlaybackStatus::Stopped,
        "clean EOF with 10s crossfade tail must NOT emit Error; got {final_snap:?}"
    );
    assert!(
        final_snap.position_ms >= 24_000,
        "EOF position must stay at end of track; got {}ms",
        final_snap.position_ms
    );
}

#[tokio::test]
async fn failed_crossmix_keeps_eof_position_instead_of_looping() {
    let wav = make_sine_wav(2, 48_000);
    let fetcher = Arc::new(SelectiveFetcher { valid_wav: wav });
    let captured = Arc::new(Mutex::new(Vec::<f32>::new()));
    let cap_clone = captured.clone();
    let sink_factory: SinkFactory = Arc::new(move || {
        let mut s = FakeSink::new(48_000, 2);
        s.captured = cap_clone.clone();
        Ok(Box::new(s))
    });

    let engine = EngineHandle::spawn(fetcher, sink_factory);
    engine.set_mix_config(true, 1000);
    engine
        .send(EngineCommand::LoadAndPlay {
            candidate: wav_candidate("https://test.invalid/ok.wav"),
            duration_ms: Some(2_000),
            refresher: None,
        })
        .await;
    engine
        .send(EngineCommand::QueueNext {
            candidate: wav_candidate("https://test.invalid/dead.wav"),
            duration_ms: Some(2_000),
            refresher: None,
        })
        .await;

    let mut rx = engine.snapshots.clone();
    let mut final_snap = rx.borrow().clone();
    let deadline = tokio::time::Instant::now() + Duration::from_secs(6);
    while tokio::time::Instant::now() < deadline {
        if tokio::time::timeout(Duration::from_millis(200), rx.changed())
            .await
            .is_ok()
        {
            final_snap = rx.borrow().clone();
            if final_snap.status == PlaybackStatus::Stopped
                || final_snap.status == PlaybackStatus::Error
            {
                break;
            }
        }
    }

    assert_eq!(final_snap.status, PlaybackStatus::Stopped);
    assert!(
        final_snap.position_ms >= 1_900,
        "failed crossmix must keep outgoing EOF position (no jump to 0ms); got {}ms",
        final_snap.position_ms
    );
}

#[tokio::test]
async fn automix_trims_intro_outro_to_overlap_vocals() {
    // Track A: 3s vocal-band (1000 Hz, 0.45) + 3s bass-only outro (80 Hz, 0.25)
    let track_a = make_two_segment_wav(48_000, 3.0, 1000.0, 0.45, 3.0, 80.0, 0.25);
    // Track B: 3s bass-only intro (80 Hz, 0.25) + 3s vocal-band (1500 Hz, 0.45)
    let track_b = make_two_segment_wav(48_000, 3.0, 80.0, 0.25, 3.0, 1500.0, 0.45);
    let fetcher = Arc::new(MultiTrackFetcher {
        tracks: vec![("a.wav", track_a), ("b.wav", track_b)],
    });
    let captured = Arc::new(Mutex::new(Vec::<f32>::new()));
    let cap_clone = captured.clone();
    let sink_factory: SinkFactory = Arc::new(move || {
        let mut s = FakeSink::new(48_000, 2);
        s.captured = cap_clone.clone();
        Ok(Box::new(s))
    });

    let engine = EngineHandle::spawn(fetcher, sink_factory);
    engine.set_mix_config(true, 2_500);
    engine
        .send(EngineCommand::LoadAndPlay {
            candidate: wav_candidate("https://test.invalid/a.wav"),
            duration_ms: Some(6_000),
            refresher: None,
        })
        .await;
    engine
        .send(EngineCommand::QueueNext {
            candidate: wav_candidate("https://test.invalid/b.wav"),
            duration_ms: Some(6_000),
            refresher: None,
        })
        .await;

    let mut rx = engine.snapshots.clone();
    let deadline = tokio::time::Instant::now() + Duration::from_secs(10);
    while tokio::time::Instant::now() < deadline {
        if tokio::time::timeout(Duration::from_millis(200), rx.changed())
            .await
            .is_ok()
        {
            if rx.borrow().status == PlaybackStatus::Stopped {
                break;
            }
        }
    }

    let samples = captured.lock().unwrap().clone();
    let mono: Vec<f32> = samples.chunks_exact(2).map(|c| 0.5 * (c[0] + c[1])).collect();
    let win = 4_800; // 100 ms
    let mut saw_simultaneous_vocals = false;
    for chunk in mono.chunks_exact(win) {
        let m1k = goertzel_mag(chunk, 48_000.0, 1000.0);
        let m15k = goertzel_mag(chunk, 48_000.0, 1500.0);
        if m1k > 0.08 && m15k > 0.08 {
            saw_simultaneous_vocals = true;
            break;
        }
    }
    assert!(
        saw_simultaneous_vocals,
        "automix must trim quiet/bass-only intro & outro so 1kHz and 1.5kHz vocals overlap!"
    );
}
