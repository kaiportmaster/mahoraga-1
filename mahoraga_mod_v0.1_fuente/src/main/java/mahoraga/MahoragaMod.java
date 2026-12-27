package mahoraga;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import net.minecraftforge.common.MinecraftForge;

@Mod(modid = "mahoraga", name = "Mahoraga", version = "0.1")
public class MahoragaMod {
    @SidedProxy(clientSide = "mahoraga.ClientProxy", serverSide = "mahoraga.CommonProxy")
    public static CommonProxy proxy;
    public static SimpleNetworkWrapper net;

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        net = NetworkRegistry.INSTANCE.newSimpleChannel("mahoraga");
        net.registerMessage(Msg.ToServer.class, Msg.class, 0, Side.SERVER);
        net.registerMessage(Msg.ToClient.class, Msg.class, 1, Side.CLIENT);
        ServerLogic logic = new ServerLogic();
        MinecraftForge.EVENT_BUS.register(logic);
        FMLCommonHandler.instance().bus().register(logic);
        proxy.init();
    }
}
