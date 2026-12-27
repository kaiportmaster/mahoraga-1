package mahoraga;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Modelo del .glb. El frente mira a -Z; +X es su derecha. */
public class Model {
    private static final ResourceLocation TEX = new ResourceLocation("mahoraga", "textures/mahoraga.png");

    private static class Part {
        float x, y, z;
        int list;
        List<float[]> v = new ArrayList<float[]>();
    }
    private final Map<String, Part> parts = new HashMap<String, Part>();

    Model() {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(Minecraft.getMinecraft().getResourceManager()
                    .getResource(new ResourceLocation("mahoraga", "mahoraga.mesh")).getInputStream(), "UTF-8"));
            Part part = null;
            String line;
            while ((line = r.readLine()) != null) {
                String[] s = line.split(" ");
                if (s[0].equals("p")) {
                    part = new Part();
                    part.x = Float.parseFloat(s[2]);
                    part.y = Float.parseFloat(s[3]);
                    part.z = Float.parseFloat(s[4]);
                    parts.put(s[1], part);
                } else {
                    float[] v = new float[5];
                    for (int i = 0; i < 5; i++) v[i] = Float.parseFloat(s[i + 1]);
                    part.v.add(v);
                }
            }
            r.close();
        } catch (Exception ex) {
            throw new RuntimeException("No se pudo cargar mahoraga.mesh", ex);
        }
        for (Part p : parts.values()) {
            p.list = GL11.glGenLists(1);
            GL11.glNewList(p.list, GL11.GL_COMPILE);
            Tessellator t = Tessellator.instance;
            t.startDrawing(GL11.GL_TRIANGLES);
            for (float[] v : p.v) t.addVertexWithUV(v[0], v[1], v[2], v[3], v[4]);
            t.draw();
            GL11.glEndList();
        }
    }

    private void turn(String pivot, float x, float y, float z) {
        Part p = parts.get(pivot);
        GL11.glTranslatef(p.x, p.y, p.z);
        GL11.glRotatef(y, 0, 1, 0);
        GL11.glRotatef(z, 0, 0, 1);
        GL11.glRotatef(x, 1, 0, 0);
        GL11.glTranslatef(-p.x, -p.y, -p.z);
    }

    private void draw(String name) { GL11.glCallList(parts.get(name).list); }

    private static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    void render(EntityLivingBase e, ClientProxy.Anim a, double x, double y, double z, float pt) {
        float age = e.ticksExisted + pt;
        float breath = (float) Math.sin(age * 0.08F);
        float amount = Math.min(1F, mix(e.prevLimbSwingAmount, e.limbSwingAmount, pt));
        float swing = (e.limbSwing - e.limbSwingAmount * (1 - pt)) * 0.45F;
        float s = (float) Math.sin(swing) * amount;
        boolean run = e.isSprinting();

        // postura base: encorvado y brazos separados
        float lean = -8 - (run ? 18 : 0) * amount + breath;
        float twist = -s * 8;
        float headX = 5, headY = (float) Math.sin(age * 0.02F) * 12 * (1 - amount);
        float rArm = -s * (run ? 55 : 30), lArm = s * (run ? 55 : 30);
        float rOut = 8 + breath * 1.5F, lOut = -rOut;
        float rElbow = 15, lElbow = 15;
        float rHip = s * (run ? 50 : 30), lHip = -rHip;
        float rKnee = -Math.max(0, (float) Math.cos(swing)) * 45 * amount;
        float lKnee = -Math.max(0, -(float) Math.cos(swing)) * 45 * amount;

        float crouch = a.land > 0 ? (float) Math.sin(a.land / 8F * Math.PI) : 0;
        if (a.air > 1) { rHip = 25; lHip = 5; rKnee = -45; lKnee = -30; rArm = lArm = 40; }
        rHip += crouch * 35; lHip += crouch * 35; rKnee -= crouch * 65; lKnee -= crouch * 65; lean -= crouch * 18;

        float b = ease((a.block + (a.blocking ? pt : -pt)) / 5F);
        rArm = mix(rArm, 75, b); lArm = mix(lArm, 75, b);
        rElbow = mix(rElbow, 80, b); lElbow = mix(lElbow, 80, b);
        rOut = mix(rOut, -20, b); lOut = mix(lOut, 20, b);
        headX = mix(headX, -12, b);

        if (a.attack != 0) {
            float t = a.time + pt;
            float hit = a.attack == Msg.PUNCH ? 6 : a.attack == Msg.HEAVY ? 12 : 8;
            float end = a.attack == Msg.HEAVY ? 24 : 14;
            float wind = ease(t / (hit - 2));            // preparacion
            float go = ease((t - (hit - 2)) / 2F);       // golpe
            float back = 1 - ease((t - hit - 3) / (end - hit - 3)); // recuperacion
            float power = a.attack == Msg.HEAVY ? 1.4F : 1F;
            if (a.attack == Msg.SWORD) {
                rArm = mix(rArm, 85, wind * back);
                rElbow = mix(rElbow, 5, wind * back);
                float yaw = mix(-80 * wind, 70, go) * back;
                rOut = mix(rOut, 15, wind * back);
                twist += yaw * 0.8F;
            } else {
                rArm = mix(rArm, mix(-45 * power, 95, go), wind * back);
                rElbow = mix(rElbow, mix(100, 5, go), wind * back);
                twist += mix(-25 * power * wind, 30 * power, go) * back;
                lean -= go * back * 15 * power;
                rKnee -= wind * back * 20; lKnee -= wind * back * 20;
                rHip += wind * back * 10; lHip += wind * back * 10;
            }
        }

        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        GL11.glRotatef(180 - mix(e.prevRenderYawOffset, e.renderYawOffset, pt), 0, 1, 0);
        GL11.glScalef(0.6F, 0.6F, 0.6F);
        GL11.glTranslatef(0, -crouch * 0.35F, 0);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glColor4f(1, 1, 1, 1);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEX);

        leg("der_pierna_1", "der_pierna_2", rHip, rKnee);
        leg("izq_piera_1", "izq_pierna_2", lHip, lKnee);
        draw("torso_inferior");

        GL11.glPushMatrix();
        turn("torso_inferior", lean, twist, 0);
        draw("torso_superior");

        GL11.glPushMatrix();
        turn("cabeza", headX - lean * 0.6F, headY - twist, 0);
        draw("cabeza");
        GL11.glPushMatrix();
        turn("rueda", 0, a.wheel + (a.wheelTime > 0 ? pt * 18 : 0), 0);
        draw("rueda");
        GL11.glPopMatrix();
        GL11.glPopMatrix();

        GL11.glPushMatrix();
        turn("der_brazo_3", rArm, 0, rOut);
        draw("der_brazo_3");
        draw("der_brazo_2");
        turn("der_brazo_1", rElbow, 0, 0);
        draw("der_brazo_1");
        GL11.glPopMatrix();

        GL11.glPushMatrix();
        turn("izq_brazo_3", lArm, 0, lOut);
        draw("izq_brazo_3");
        draw("izq");
        turn("izq_brazo_1", lElbow, 0, 0);
        draw("izq_brazo_1");
        GL11.glPopMatrix();

        GL11.glPopMatrix();
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glPopMatrix();
    }

    private void leg(String upper, String lower, float hip, float knee) {
        GL11.glPushMatrix();
        turn(upper, hip, 0, 0);
        draw(upper);
        turn(lower, knee, 0, 0);
        draw(lower);
        GL11.glPopMatrix();
    }
}
