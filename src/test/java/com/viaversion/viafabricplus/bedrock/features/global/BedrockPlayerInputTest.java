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

package com.viaversion.viafabricplus.bedrock.features.global;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.InteractPacketPayload_Action;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.PlayerAuthInputData;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class BedrockPlayerInputTest {

    private final EmbeddedChannel channel = new EmbeddedChannel();

    @AfterEach
    void close() {
        this.channel.finishAndReleaseAll();
    }

    @Test
    void ignoresInputUntilThePlayerSpawns() {
        final UserConnection user = connection(this.channel);
        try (var packets = mockStatic(PacketWrapper.class)) {
            BedrockPlayerInput.openInventory(null);
            BedrockPlayerInput.setSwimming(null, true);

            final UserConnection unbound = mock(UserConnection.class);
            BedrockPlayerInput.openInventory(unbound);
            BedrockPlayerInput.setSwimming(unbound, true);

            BedrockPlayerInput.openInventory(user);
            BedrockPlayerInput.setSwimming(user, true);

            when(user.get(EntityTracker.class)).thenReturn(mock(EntityTracker.class));
            BedrockPlayerInput.openInventory(user);
            BedrockPlayerInput.setSwimming(user, false);
            packets.verifyNoInteractions();
        }
    }

    @Test
    void ignoresInputDuringDisconnectAndAfterClose() {
        final UserConnection user = connection(this.channel);
        final ClientPlayerEntity player = spawn(user, 12L);
        try (var packets = mockStatic(PacketWrapper.class)) {
            when(user.isPendingDisconnect()).thenReturn(true);
            BedrockPlayerInput.openInventory(user);
            BedrockPlayerInput.setSwimming(user, true);
            when(user.isPendingDisconnect()).thenReturn(false);
            this.channel.close();
            BedrockPlayerInput.openInventory(user);
            BedrockPlayerInput.setSwimming(user, false);
            packets.verifyNoInteractions();
            verifyNoInteractions(player);
        }
    }

    @Test
    void sendsInventoryAndSwimmingToTheCurrentPlayerAfterReconnect() {
        final EmbeddedChannel firstChannel = new EmbeddedChannel();
        try {
            final UserConnection first = connection(firstChannel);
            final ClientPlayerEntity oldPlayer = spawn(first, 15L);
            assertInventoryPacket(first, 15L);
            BedrockPlayerInput.setSwimming(first, true);
            verify(oldPlayer).addAuthInputData(PlayerAuthInputData.StartSwimming);
            firstChannel.close();

            final UserConnection next = connection(this.channel);
            final long newId = 0x100000030L;
            final ClientPlayerEntity newPlayer = spawn(next, newId);
            assertInventoryPacket(next, newId);
            BedrockPlayerInput.setSwimming(next, false);
            verify(newPlayer).addAuthInputData(PlayerAuthInputData.StopSwimming);
            verify(oldPlayer).runtimeId();
            verifyNoMoreInteractions(oldPlayer);
        } finally {
            firstChannel.finishAndReleaseAll();
        }
    }

    private static UserConnection connection(final EmbeddedChannel channel) {
        final UserConnection user = mock(UserConnection.class);
        when(user.getChannel()).thenReturn(channel);
        return user;
    }

    private static ClientPlayerEntity spawn(final UserConnection user, final long runtimeId) {
        final EntityTracker tracker = mock(EntityTracker.class);
        final ClientPlayerEntity player = mock(ClientPlayerEntity.class);
        when(user.get(EntityTracker.class)).thenReturn(tracker);
        when(tracker.getClientPlayer()).thenReturn(player);
        when(player.runtimeId()).thenReturn(runtimeId);
        return player;
    }

    private static void assertInventoryPacket(final UserConnection user, final long expectedId) {
        final PacketWrapper interact = spy(new PacketWrapperImpl(ServerboundBedrockPackets.INTERACT, null, user));
        doNothing().when(interact).sendToServer(BedrockProtocol.class);
        try (var packets = mockStatic(PacketWrapper.class)) {
            packets.when(() -> PacketWrapper.create(ServerboundBedrockPackets.INTERACT, user)).thenReturn(interact);
            BedrockPlayerInput.openInventory(user);
            verify(interact).sendToServer(BedrockProtocol.class);
        }

        final ByteBuf data = Unpooled.buffer();
        try {
            interact.writeToBuffer(data);
            assertEquals(ServerboundBedrockPackets.INTERACT.getId(), Types.VAR_INT.readPrimitive(data));
            assertEquals(InteractPacketPayload_Action.OpenInventory.getValue(), data.readUnsignedByte());
            assertEquals(expectedId, BedrockTypes.UNSIGNED_VAR_LONG.read(data));
            assertNull(BedrockTypes.OPTIONAL_POSITION_3F.read(data));
            assertFalse(data.isReadable());
        } finally {
            data.release();
        }
    }

}
