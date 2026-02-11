package net.mctitan.data;

import org.bukkit.plugin.java.JavaPlugin;

public class YamlSaver extends JavaPlugin {
    private static YamlSaver instance;
    
    public YamlSaver() {
        instance = this;
    }
    
    @Override
    public void onEnable() {}
    
    public static YamlSaver instance() {
        return instance;
    }
        
    public static class Help extends BaseData {
        public int a;
        private Help b;
        private Help() { this.a = -1; this.b = null; }
        public Help(int a) { this.a = a; this.b = new Help(); }
    }
}
