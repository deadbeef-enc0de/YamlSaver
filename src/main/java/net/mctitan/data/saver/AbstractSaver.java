package net.mctitan.data.saver;

import net.mctitan.data.BaseData;
import net.mctitan.data.BasicData;
import net.mctitan.data.UUID;
import net.mctitan.data.YamlSaver;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;

public abstract class AbstractSaver {
    private static final HashMap<String,AbstractSaver> savers = new HashMap<>();
    
    private HashMap<Class<?>, HashSet<BaseData>> loaded = new HashMap<>();
    
    public AbstractSaver() {}
    
    protected static void saver(String name, AbstractSaver saver) { savers.put(name, saver); }
    protected static AbstractSaver saver(String name) {
        if(savers.containsKey(name)) {
            return savers.get(name);
        }
        
        return null;
    }
    
    public abstract String datafolderpath();
    
    public File file(BaseData basedata) { return file(basedata.uuid, basedata.getClass()); }
    public File file(java.util.UUID uuid, Class<?> clazz) { return file(String.format("%s.yml", uuid.toString()), clazz); }
    public File file(UUID uuid, Class<?> clazz) { return file(String.format("%s.yml", uuid.toString()), clazz); }
    public File file(String filename, Class<?> clazz) {
        String filepath = String.format("%s%s%s%s%s",
            datafolderpath(), File.separator, clazz.getCanonicalName(), File.separator, filename
        );
        File file = new File(filepath);
        
        if(!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }
        
        return file;
    }
    
    protected void add(BaseData basedata) {
        Class<?> clazz = basedata.getClass();
        if(!loaded.containsKey(clazz)) {
            loaded.put(clazz, new HashSet<>());
        }
        
        if(!loaded.get(clazz).contains(basedata)) {
            loaded.get(clazz).add(basedata);
        }
    }
    
    public <T> T load(java.util.UUID uuid, Class<T> clazz) { return load(new UUID(uuid), clazz); }
    public <T> T load(UUID uuid, Class<T> clazz) { return (T)load(file(uuid, clazz), true); }
    protected BaseData load(File file) { return load(file, false); }
    protected BaseData load(File file, boolean suppress) {
        Class<?> clazz = null;
        try {
            clazz = Class.forName(file.getParentFile().getName());
        } catch(ClassNotFoundException cnfe) {
            if(!suppress) {
                YamlSaver.instance().getLogger().log(Level.WARNING, String.format("%s could not be found or was not loaded before this",
                    file.getParentFile().getName()
                ));
            }
            return null;
        }
        
        return (BaseData)load(file, clazz, suppress);
    }
    
    protected <T> T load(File file, Class<T> clazz, boolean suppress) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.load(file);
        } catch(IOException ioe) {
            if(!suppress) {
                YamlSaver.instance().getLogger().log(Level.WARNING, String.format("%s could not be opened",
                    file.getAbsolutePath()
                ));
            }
            return null;
        } catch(InvalidConfigurationException ice) {
            if(!suppress) {
                YamlSaver.instance().getLogger().log(Level.WARNING, String.format("%s contains an invalid configuration",
                    file.getAbsolutePath()
                ));
            }
            return null;
        }
        
        BasicData basicdata = BasicData.loadConfig(YamlSaver.instance().getLogger(), clazz, config);
        if(!(basicdata instanceof BaseData)) {
            if(!suppress) {
                YamlSaver.instance().getLogger().log(Level.WARNING, String.format("%s does not contain a BaseData",
                    file.getAbsolutePath()
                ));
            }
            return null;
        }
        
        BaseData basedata = (BaseData)basicdata;
        add(basedata);
        return (T)basedata;
    }
    
    public void loadall(Class<?> clazz) { loadall(clazz, true); }
    public void loadall(Class<?> clazz, boolean checkdatafolder) {
        File datafolder = new File(datafolderpath());
        if(checkdatafolder) {
            if(!datafolder.exists()) {
                return;
            } else if(!datafolder.isDirectory()) {
                YamlSaver.instance().getLogger().log(Level.WARNING, String.format("%s exists but is not a directory",
                    datafolder.getAbsolutePath()
                ));
                return;
            }
        }
        
        File classfile = new File(String.format("%s%s%s", datafolder.getAbsolutePath(), File.separator, clazz.getName()));
        if(!classfile.exists()) {
            return;
        } else if(!classfile.isDirectory()) {
            YamlSaver.instance().getLogger().log(Level.WARNING, String.format("%s exists but is not a directory",
                classfile.getAbsolutePath()
            ));
            return;
        }
            
        for(File datafile : classfile.listFiles()) {
            load(datafile);
        }
    }
    
    public void loadall() {
        File datafolder = new File(datafolderpath());
        if(!datafolder.exists()) {
            return;
        } else if(!datafolder.isDirectory()) {
            YamlSaver.instance().getLogger().log(Level.WARNING, String.format("%s exists but is not a directory",
                datafolder.getAbsolutePath()
            ));
            return;
        }
        
        for(File classfile : datafolder.listFiles()) {
            Class<?> clazz = null;
            try {
                clazz = Class.forName(classfile.getName());
            } catch(ClassNotFoundException cnfe) {
                YamlSaver.instance().getLogger().log(Level.WARNING, String.format("Cannot load %s objects, not found or loaded before this",
                    classfile.getName()
                ));
                continue;
            }
            
            loadall(clazz, false);
        }
    }
    
    public void unload(BaseData basedata) {
        Class<?> clazz = basedata.getClass();
        if(loaded.containsKey(clazz)) {
            loaded.get(clazz).remove(basedata);
        }
    }
    
    public Set<BaseData> get(Class<?> clazz) {
        if(loaded.containsKey(clazz)) {
            return Collections.unmodifiableSet(loaded.get(clazz));
        }
        return new HashSet<>();
    }
    
    public void save(BaseData basedata) {
        add(basedata);
        
        File file = file(basedata);
        YamlConfiguration yaml = basedata.getConfig(YamlSaver.instance().getLogger(), basedata.getClass());
        try {
            yaml.save(file);
        } catch(IOException ioe) {
            YamlSaver.instance().getLogger().log(Level.WARNING, String.format("%s could not be opened",
                file.getAbsolutePath()
            ));
        }
    }
    
    public void remove(BaseData basedata) {
        unload(basedata);
        File file = file(basedata);
        file.delete();
    }
}
