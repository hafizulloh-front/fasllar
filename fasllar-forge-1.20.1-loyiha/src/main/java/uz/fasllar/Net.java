package uz.fasllar;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class Net {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Fasllar.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    public record Sync(int season, float x, float z, float power) {
        void write(FriendlyByteBuf buf) {
            buf.writeInt(season);
            buf.writeFloat(x);
            buf.writeFloat(z);
            buf.writeFloat(power);
        }

        static Sync read(FriendlyByteBuf buf) {
            return new Sync(buf.readInt(), buf.readFloat(), buf.readFloat(), buf.readFloat());
        }
    }

    static void register() {
        CHANNEL.registerMessage(0, Sync.class, Sync::write, Sync::read, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> {
                Season.current = Season.values()[msg.season()];
                Season.windX = msg.x();
                Season.windZ = msg.z();
                Season.windPower = msg.power();
            });
            ctx.get().setPacketHandled(true);
        });
    }

    static void sendAll() {
        CHANNEL.send(PacketDistributor.ALL.noArg(),
                new Sync(Season.current.ordinal(), Season.windX, Season.windZ, Season.windPower));
    }
}
