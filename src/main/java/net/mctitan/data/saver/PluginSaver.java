package net.mctitan.data.saver;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

public class PluginSaver extends AbstractSaver {
    private JavaPlugin plugin;
    private String datafolderpath;
            
    private PluginSaver(JavaPlugin plugin) {
        this.plugin = plugin;
        this.datafolderpath = String.format("%s%syaml",
            plugin.getDataFolder().getAbsolutePath(), File.separator
        );
    }
    
    public static PluginSaver saver(JavaPlugin plugin) {
        String name = plugin.getName();
        AbstractSaver saver = AbstractSaver.saver(name);
        if(saver != null && saver instanceof PluginSaver) {
            return (PluginSaver)saver;
        }
        
        PluginSaver pluginsaver = new PluginSaver(plugin);
        AbstractSaver.saver(name, pluginsaver);
        return pluginsaver;
    }
    
    @Override public String datafolderpath() { return datafolderpath; }
}
