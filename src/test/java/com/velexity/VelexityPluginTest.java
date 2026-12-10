package com.velexity;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;
public class VelexityPluginTest {
    public static void main(String[] args) throws Exception {
        ExternalPluginManager.loadBuiltin(VelexityPlugin.class);
        RuneLite.main(args);
    }
}
