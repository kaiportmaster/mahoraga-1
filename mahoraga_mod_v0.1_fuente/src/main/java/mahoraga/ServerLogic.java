package mahoraga;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

public class ServerLogic {
    static final Queue<Object[]> QUEUE = new ConcurrentLinkedQueue<Object[]>();

    static class State {
        boolean blocking;
        int attack, impact, cooldown;
        Map<String, Integer> adapted = new HashMap<String, Integer>();
    }
    private final Map<UUID, State> states = new HashMap<UUID, State>();

    private void tell(EntityPlayer p, int action) {
        MahoragaMod.net.sendToAll(new Msg(p.getEntityId(), action));
    }

    private void handle(EntityPlayer p, int action) {
        State s = states.get(p.getUniqueID());
        if (action == Msg.TOGGLE) {
            if (s == null) { states.put(p.getUniqueID(), new State()); tell(p, Msg.ON); }
            else { states.remove(p.getUniqueID()); tell(p, Msg.OFF); }
            p.worldObj.playSoundAtEntity(p, "mob.wither.spawn", 0.6F, 0.7F);
            return;
        }
        if (s == null) return;
        if (action == Msg.BLOCK_ON || action == Msg.BLOCK_OFF) {
            s.blocking = action == Msg.BLOCK_ON;
            tell(p, action);
            return;
        }
        if (s.cooldown > 0 || s.blocking) return;
        s.attack = action;
        s.impact = action == Msg.PUNCH ? 6 : action == Msg.HEAVY ? 12 : 8;
        s.cooldown = action == Msg.PUNCH ? 16 : action == Msg.HEAVY ? 60 : 50;
        tell(p, action);
    }

    private void hit(EntityPlayer p, int attack) {
        float damage = attack == Msg.PUNCH ? 35 : attack == Msg.HEAVY ? 80 : 100;
        double push = attack == Msg.HEAVY ? 2.0 : 0.6;
        Vec3 look = p.getLookVec();
        for (Object o : p.worldObj.getEntitiesWithinAABBExcludingEntity(p, p.boundingBox.expand(5, 3, 5))) {
            Entity t = (Entity) o;
            if (!(t instanceof EntityLivingBase)) continue;
            double dx = t.posX - p.posX, dz = t.posZ - p.posZ, d = Math.sqrt(dx * dx + dz * dz);
            if (d > 5 || d < 0.01) continue;
            double facing = (dx * look.xCoord + dz * look.zCoord) / d;
            if (facing < (attack == Msg.SWORD ? 0.0 : 0.6)) continue;
            if (t.attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(p), damage)) {
                t.addVelocity(dx / d * push, 0.3, dz / d * push);
                t.velocityChanged = true;
            }
        }
        p.worldObj.playSoundAtEntity(p, "random.explode", attack == Msg.PUNCH ? 0.3F : 0.8F, 1.3F);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Object[] q;
        while ((q = QUEUE.poll()) != null) handle((EntityPlayer) q[0], (Integer) q[1]);
    }

    @SubscribeEvent
    public void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.worldObj.isRemote) return;
        State s = states.get(e.player.getUniqueID());
        if (s == null) return;
        if (s.cooldown > 0) s.cooldown--;
        if (s.impact > 0 && --s.impact == 0 && e.player.isEntityAlive()) hit(e.player, s.attack);
    }

    // Bloqueo (75 %) y adaptacion: cada golpe del mismo tipo quita 20 %, al 5.o es inmune
    @SubscribeEvent
    public void hurt(LivingHurtEvent e) {
        if (!(e.entityLiving instanceof EntityPlayer) || e.entityLiving.worldObj.isRemote) return;
        State s = states.get(e.entityLiving.getUniqueID());
        if (s == null || "outOfWorld".equals(e.source.damageType)) return;
        Integer old = s.adapted.get(e.source.damageType);
        int level = old == null ? 0 : old;
        e.ammount *= 1F - level * 0.2F;
        if (s.blocking) e.ammount *= 0.25F;
        if (level < 5) {
            s.adapted.put(e.source.damageType, level + 1);
            tell((EntityPlayer) e.entityLiving, Msg.ADAPT);
            e.entityLiving.worldObj.playSoundAtEntity(e.entityLiving, "random.anvil_land", level == 4 ? 1F : 0.4F, level == 4 ? 0.6F : 1.4F);
        }
    }
}
