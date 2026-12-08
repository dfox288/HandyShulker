package dev.handy.mods.handyshulker.net;

import dev.handy.mods.handyshulker.HandyShulker;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Empty C2S payload that only exists so the server registers a receiver for it.
 * Fabric tells the client which channels the server listens on, so
 * {@code ClientPlayNetworking.canSend(TYPE)} reveals whether the server runs
 * Handy Shulker. It is never actually sent.
 */
public record ServerPresencePayload() implements CustomPacketPayload {

	public static final Type<ServerPresencePayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(HandyShulker.MOD_ID, "server_presence"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ServerPresencePayload> CODEC =
			StreamCodec.unit(new ServerPresencePayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
