package net.mctitan.data.saver;

import net.mctitan.data.BaseData;
import net.mctitan.data.UUID;
import net.mctitan.data.YamlSaver;

import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

public class WorldSaver extends AbstractSaver {
    private JavaPlugin plugin;
    private World world;
    private String datafolderpath;
    private String chunkfolderpath;
    private Map<Location,Set<BaseData>> cache = new HashMap<>();
    
    private WorldSaver(JavaPlugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
        this.datafolderpath = String.format("%s%syaml%s%s%sby-uuid",
            world.getWorldFolder().getAbsolutePath(), File.separator, File.separator,
            plugin.getName(), File.separator
        );
        this.chunkfolderpath = String.format("%s%syaml%s%s%sby-location",
            world.getWorldFolder().getAbsolutePath(), File.separator, File.separator,
            plugin.getName(), File.separator
        );
    }
    
    public static WorldSaver saver(JavaPlugin plugin, World world) {
        String name = String.format("%s.%s", plugin.getName(), world.getName());
        AbstractSaver saver = AbstractSaver.saver(name);
        if(saver != null && saver instanceof PluginSaver) {
            return (WorldSaver)saver;
        }
        
        WorldSaver worldsaver = new WorldSaver(plugin, world);
        AbstractSaver.saver(name, worldsaver);
        return worldsaver;
    }
    
    @Override public String datafolderpath() { return datafolderpath; }
    public String chunkfolderpath() { return chunkfolderpath; }
    public String chunkpath(Class clazz, int x, int z) {
        return String.format("%s%s%s%s%d_%d", chunkfolderpath, File.separator, clazz.getName(), File.separator, x, z);
    }
    
    public File chunkfolder(Class clazz, int x, int z) { return new File(chunkpath(clazz,x,z)); }
    
    public File file(int x, int z, BaseData basedata) { return file(x, z, basedata.getClass(), basedata.uuid); }
    public File file(int x, int z, Class clazz, java.util.UUID uuid) { return file(x, z, clazz, new UUID(uuid)); }
    public File file(int x, int z, Class clazz, UUID uuid) {
        String filepath = String.format("%s%s%s.yml", chunkpath(clazz, x, z), File.separator, uuid.toString());
        File file = new File(filepath);
        
        if(!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }
        
        return file;
    }
    
    private <T> void load(int x, int z, Class<T> clazz) {
        // get the chunk folder
        File chunkfolder = chunkfolder(clazz, x, z);
        if(!chunkfolder.exists()) {
            return;
        }
        
        // if cache doesn't have this chunk, add it
        Location location = new Location(x, z);
        if(!cache.containsKey(location)) {
            cache.put(location, new HashSet<>());
        }
        
        // load each file in the chunk folder
        for(File file : chunkfolder.listFiles()) {
            cache.get(location).add((BaseData)super.load(file, clazz, false));
        }
    }
    
    public <T> Set<T> get(int x, int z, Class<T> clazz) {
        Location location = new Location(x, z);
        if(!cache.containsKey(location)) {
            load(x, z, clazz);
        }
        
        if(!cache.containsKey(location)) {
            return new HashSet<>();
        }
        return (Set<T>)cache.get(location);
    }
    
    public void save(BaseData basedata) { throw new UnsupportedOperationException(); }
    public void save(int x, int z, BaseData basedata) {
        // save the file normally
        super.save(basedata);
        
        // check to see if the chunk symlink exists
        File file = file(x, z, basedata);

        // create parent directories if needed
        if(!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }

        // save the full file again, world do NOT Like symlinks anymore
        YamlConfiguration yaml = basedata.getConfig(YamlSaver.instance().getLogger(), basedata.getClass());
        try {
            yaml.save(file);
        } catch(IOException ioe) {
            YamlSaver.instance().getLogger().log(Level.WARNING, String.format("%s could not be opened",
                    file.getAbsolutePath()
            ));
        }
    }
    
    public void remove(BaseData basedata) { throw new UnsupportedOperationException(); }
    public void remove(int x, int z, BaseData basedata) {
        // remove symlink first
        File file = file(x, z, basedata);
        if(file.exists()) {
            file.delete();
        }
        
        // remove file as normal
        super.remove(basedata);
    }
    
    private class Location {
        private int x;
        private int z;
        
        public Location(int x, int z) {
            this.x = x;
            this.z = z;
        }
        
        public int x() { return x; }
        public int z() { return z; }
        
        @Override
        public boolean equals(Object object) {
            if(!(object instanceof Location)) {
                return false;
            }
            
            Location location = (Location)object;
            return this.x == location.x &&
                   this.z == location.z;
        }

        @Override
        public int hashCode() {
            int hash = 3;
            hash = 59 * hash + this.x;
            hash = 59 * hash + this.z;
            return hash;
        }
    }
}
