/*
 * This file is part of ViaFabricPlus Bedrock - https://github.com/ViaVersionAddons/viafabricplus-bedrock
 * Copyright (C) 2026 ViaVersion and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.bedrock.injection.mixin.core.performance;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Returns 0 when a version is compared with itself, before ViaVersion looks up any custom comparator, so such checks
 * skip the comparator work. The injection is optional, so a changed compareTo only loses the fast path.
 */
@Mixin(value = ProtocolVersion.class, remap = false)
public abstract class MixinProtocolVersionCompare {

    @Inject(method = "compareTo(Lcom/viaversion/viaversion/api/protocol/version/ProtocolVersion;)I", at = @At("HEAD"),
            cancellable = true, require = 0)
    private void compareSameVersion(final ProtocolVersion other, final CallbackInfoReturnable<Integer> cir) {
        if ((Object) this == other) cir.setReturnValue(0);
    }

}
