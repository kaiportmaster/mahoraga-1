package mahoraga;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class Msg implements IMessage {
    public static final int TOGGLE = 0, PUNCH = 1, HEAVY = 2, SWORD = 3, BLOCK_ON = 4, BLOCK_OFF = 5, ON = 6, OFF = 7, ADAPT = 8;
    public int id, action;

    public Msg() {}
    public Msg(int id, int action) { this.id = id; this.action = action; }
    public void toBytes(ByteBuf b) { b.writeInt(id); b.writeByte(action); }
    public void fromBytes(ByteBuf b) { id = b.readInt(); action = b.readByte(); }

    public static class ToServer implements IMessageHandler<Msg, IMessage> {
        public IMessage onMessage(Msg m, MessageContext c) {
            ServerLogic.QUEUE.add(new Object[] { c.getServerHandler().playerEntity, m.action });
            return null;
        }
    }
    public static class ToClient implements IMessageHandler<Msg, IMessage> {
        public IMessage onMessage(Msg m, MessageContext c) {
            MahoragaMod.proxy.receive(m);
            return null;
        }
    }
}
