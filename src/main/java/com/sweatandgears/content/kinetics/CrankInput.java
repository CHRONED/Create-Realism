package com.sweatandgears.content.kinetics;

import com.sweatandgears.SweatAndGears;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

// Tenths of a degree, positive clockwise. An idle heartbeat carries zero motion.
public record CrankInput(BlockPos pos, byte arc) implements CustomPacketPayload {
    public static final byte RELEASE = Byte.MIN_VALUE;
    private static final Type<CrankInput> TYPE = new Type<>(SweatAndGears.asResource("crank_input"));
    private static final StreamCodec<ByteBuf, CrankInput> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CrankInput::pos, ByteBufCodecs.BYTE, CrankInput::arc, CrankInput::new);

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (input, context) ->
                CrankDrive.input(context.player(), input));
    }

    @Override
    public Type<CrankInput> type() {
        return TYPE;
    }
}
