/*
 * This file is part of ViaFabricPlus Bedrock - https://github.com/ViaVersionAddons/viafabricplus-bedrock
 * Copyright (C) 2021-2026 the original authors
 *                         - Florian Reuth <git@florianreuth.de>
 *                         - RK_01/RaphiMC
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.viaversion.viafabricplus.bedrock.injection.mixin.core.performance;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.protocol.SpecialProtocolVersion;
import java.util.Comparator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Keeps the first comparator a special version returns. The Bedrock target is a special version, and ViaFabricPlus
 * compares the target version for every glyph and {@code Mth.sin} call, so each comparison otherwise captured a new
 * comparator. The comparator only reads final fields, so a racing first call is harmless.
 */
@Mixin(value = SpecialProtocolVersion.class, remap = false)
public abstract class MixinSpecialProtocolVersion {

    @Unique
    private Comparator<ProtocolVersion> viaFabricPlusBedrock$comparator;

    @WrapMethod(method = "customComparator", require = 0)
    private Comparator<ProtocolVersion> keepComparator(Operation<Comparator<ProtocolVersion>> original) {
        Comparator<ProtocolVersion> comparator = this.viaFabricPlusBedrock$comparator;
        if (comparator == null) {
            comparator = original.call();
            this.viaFabricPlusBedrock$comparator = comparator;
        }
        return comparator;
    }

}
