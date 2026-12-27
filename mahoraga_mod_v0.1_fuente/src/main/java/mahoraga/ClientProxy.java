package mahoraga;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;

public class ClientProxy extends CommonProxy {
    static class Anim {
        int attack, time, block, wheelTime, land, air;
        boolean blocking;
        float wheel;
    }
    private final Map<Integer, Anim> anims = new ConcurrentHashMap<Integer, Anim>();
    private KeyBinding toggle, punch, heavy, sword, block;
    private boolean wasBlocking;
    private int oldView;
    private float partial;
    private Model model;

    private KeyBinding key(String name, int code) {
        KeyBinding k = new KeyBinding("key.mahoraga." + name, code, "key.categories.mahoraga");
        ClientRegistry.registerKeyBinding(k);
        return k;
    }

    @Override
    public void init() {
        toggle = key("toggle", Keyboard.KEY_G);
        punch = key("punch", Keyboard.KEY_R);
        heavy = key("heavy", Keyboard.KEY_F);
        sword = key("sword", Keyboard.KEY_V);
        block = key("block", Keyboard.KEY_C);
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);
    }

    private void send(int action) { MahoragaMod.net.sendToServer(new Msg(0, action)); }

    @Override
    public void receive(Msg m) {
        Minecraft mc = Minecraft.getMinecraft();
        boolean mine = mc.thePlayer != null && mc.thePlayer.getEntityId() == m.id;
        if (m.action == Msg.ON) {
            anims.put(m.id, new Anim());
            if (mine) { oldView = mc.gameSettings.thirdPersonView; mc.gameSettings.thirdPersonView = 1; }
            return;
        }
        Anim a = anims.get(m.id);
        if (a == null) return;
        if (m.action == Msg.OFF) {
            anims.remove(m.id);
            if (mine) mc.gameSettings.thirdPersonView = oldView;
        } else if (m.action == Msg.BLOCK_ON) a.blocking = true;
        else if (m.action == Msg.BLOCK_OFF) a.blocking = false;
        else if (m.action == Msg.ADAPT) a.wheelTime = 20;
        else { a.attack = m.action; a.time = 0; }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) { anims.clear(); return; }
        if (toggle.isPressed()) send(Msg.TOGGLE);
        if (punch.isPressed()) send(Msg.PUNCH);
        if (heavy.isPressed()) send(Msg.HEAVY);
        if (sword.isPressed()) send(Msg.SWORD);
        boolean b = block.getIsKeyPressed();
        if (b != wasBlocking) { wasBlocking = b; send(b ? Msg.BLOCK_ON : Msg.BLOCK_OFF); }
        for (Map.Entry<Integer, Anim> en : anims.entrySet()) {
            Anim a = en.getValue();
            if (a.attack != 0 && ++a.time > (a.attack == Msg.HEAVY ? 24 : 14)) a.attack = 0;
            a.block = Math.max(0, Math.min(5, a.block + (a.blocking ? 1 : -1)));
            if (a.wheelTime > 0) { a.wheelTime--; a.wheel += 18; }
            net.minecraft.entity.Entity p = mc.theWorld.getEntityByID(en.getKey());
            if (p == null) continue;
            boolean inAir = Math.abs(p.posY - p.prevPosY) > 0.05;
            if (inAir) a.air++;
            else { if (a.air > 5) a.land = 8; a.air = 0; }
            if (a.land > 0) a.land--;
        }
    }

    @SubscribeEvent
    public void renderTick(TickEvent.RenderTickEvent e) { partial = e.renderTickTime; }

    @SubscribeEvent
    public void render(RenderLivingEvent.Pre e) {
        EntityLivingBase p = e.entity;
        if (!(p instanceof net.minecraft.entity.player.EntityPlayer)) return;
        Anim a = anims.get(p.getEntityId());
        if (a == null) return;
        e.setCanceled(true);
        if (model == null) model = new Model();
        model.render(p, a, e.x, e.y, e.z, partial);
    }
}
