package com.softify

import com.softify.core.native.SoftifyNativeLibrary
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Guards the JNA-to-Rust C-ABI parameter list so spatial/8D/reverb arguments can never drift again.
 */
class NativeAbiContractTest {
    @Test
    fun spatialConfigSignatureHasAll11Parameters() {
        val method = SoftifyNativeLibrary::class.java.methods
            .first { it.name == "sfy_audio_set_spatial_config" }
        val types = method.parameterTypes.map { it.simpleName }
        assertEquals(
            listOf(
                "Pointer",  // handle
                "boolean",  // widening_enabled
                "int",      // widening_3d_pct
                "boolean",  // eight_d_enabled
                "float",    // eight_d_speed_hz
                "int",      // eight_d_depth_pct
                "boolean",  // reverb_enabled
                "int",      // reverb_mix_pct
                "int",      // reverb_room_pct
                "int",      // reverb_damp_pct
                "boolean",  // mono_enabled
            ),
            types,
        )
    }
}
