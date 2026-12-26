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

package com.viaversion.viafabricplus.bedrock.protocoltranslator.network;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.netty.util.AttributeKey;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import net.raphimc.viabedrock.api.util.CryptUtil;
import net.raphimc.viabedrock.api.util.Fnv1;
import net.raphimc.viabedrock.protocol.storage.AuthData;

public final class OfflineBedrockIdentity {

    public static final AttributeKey<AuthData> AUTH_DATA = AttributeKey.valueOf(OfflineBedrockIdentity.class, "authData");

    private OfflineBedrockIdentity() {
    }

    // Adapted from ViaBedrock LoginPackets, copyright (C) 2023-2026 RK_01/RaphiMC and contributors.
    // ViaBedrock normally creates the offline identity during login, after NetherNet needs it.
    public static AuthData create(final String username) {
        final KeyPair keyPair = CryptUtil.generateEcdsa384KeyPair();
        final String publicKey = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
        final long nameHash = Fnv1.fnv1_64(username.getBytes(StandardCharsets.UTF_8));
        final String xuid = Long.toString(Math.abs(nameHash));
        final UUID uuid = UUID.nameUUIDFromBytes(("pocket-auth-1-xuid:" + xuid).getBytes(StandardCharsets.UTF_8));
        final Instant now = Instant.now();
        final String token = Jwts.builder()
            .header().add("x5u", publicKey).and()
            .claim(Claims.AUDIENCE, "api://auth-minecraft-services/multiplayer")
            .claim("cpk", publicKey)
            .claim("leguuid", uuid)
            .claim("mid", Long.toHexString(nameHash).toUpperCase(Locale.ROOT))
            .claim("nid", "")
            .claim("nname", "")
            .claim("pid", "")
            .claim("pname", "")
            .claim("xid", xuid)
            .claim("xname", username)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(1, ChronoUnit.HOURS)))
            .signWith(keyPair.getPrivate(), Jwts.SIG.ES384)
            .compact();
        return new AuthData(token, keyPair);
    }

}
