/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package net.mctitan.data;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 *
 * @author colin
 */
public class BasicData {
    private static final String TYPE_KEY = "yamlsavertype";
    private static final String DATA_KEY = "yamlsaverdata";
    
    private static boolean isFieldEnum(Field field) {
        Type type = field.getGenericType();
        return (type instanceof Class) && ((Class<?>)type).isEnum();
    }
    
    private static YamlConfiguration convert(Map<String,Object> map) {
        YamlConfiguration yaml = new YamlConfiguration();

        // put everything in the map into the YamlConfiguration
        for(Map.Entry<String,Object> entry : map.entrySet()) {
            if(entry.getValue() instanceof Map) {
                yaml.set(entry.getKey(), convert((Map<String,Object>)entry.getValue()));
            } else {
                yaml.set(entry.getKey(), entry.getValue());
            }
        }
        
        return yaml;
    }
    
    public YamlConfiguration getConfig(Logger logger, Class declared) {
        YamlConfiguration config = new YamlConfiguration();
        
        Class clazz = this.getClass();
        if(clazz != declared) {
            config.set(TYPE_KEY, clazz.getCanonicalName());
        }
        
        // keep getting fields until you hit the BasicData class
        // The BasicData class has no data fields and is the base of all data
        while(clazz != BasicData.class) {
            // get declared fields for the current class
            for(Field field : clazz.getDeclaredFields()) {
                // static and transient fields are not saved/loaded
                if(Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
                    continue;
                }
                
                // make the field accessible to YamlSaver
                field.setAccessible(true);
                
                // get the object and if not possible skip it throwing an error
                Object object = null;
                try {
                    object = field.get(this);
                } catch(IllegalAccessException iae) {
                    logger.log(Level.SEVERE, String.format("%s could not access %s",
                        clazz.getCanonicalName(), field.getName()
                    ));
                }
                if(object == null) {
                    continue;
                }
                
                /* The following code starts to look at the data type of what
                 * is being saved and changes how it is saved to the YamlConfiguration
                 * based on the type of object
                */
                
                // check for saving an Enumeration as a string type
                if(isFieldEnum(field)) {
                    String value = object.toString();
                    config.set(field.getName(), value);
                }
                
                // check for saving an ItemStack as a Map<String,Object> type
                else if(ItemStack.class.isAssignableFrom(field.getType())) {
                    ItemStack itemstack = (ItemStack)object;
                    config.set(field.getName(), itemstack.serialize());
                }
                
                // check for saving a Collection as a List
                else if(Collection.class.isAssignableFrom(field.getType())) {
                    // get object as a Collection
                    Collection<Object> collection = (Collection<Object>)object;
                    
                    // make a sub YamlConfiguration object
                    YamlConfiguration subyaml = new YamlConfiguration();
                    
                    // set the type of the collection since we change it to list
                    subyaml.set(TYPE_KEY, field.getType().getCanonicalName());
                    
                    // make a list to save the data in
                    List<Object> collectionlist = new LinkedList<>();
                    
                    // make sure the collection has elements in it
                    if(collection.size() > 0) {
                        // get the type inside of the collection
                        Class<?> collectiontype = (Class<?>)((ParameterizedType)field.getGenericType()).getActualTypeArguments()[0];
                        
                        // move the data over to the listcollection
                        for(Object collectionobject : collection) {
                            // save BasicData in the Collection as YamlConfiguration
                            if(BasicData.class.isAssignableFrom(collectiontype)) {
                                BasicData basicdata = (BasicData)collectionobject;
                                collectionlist.add(basicdata.getConfig(logger, collectiontype));
                            }
                            
                            // save BaseField in the Collection as String
                            else if(BaseField.class.isAssignableFrom(collectiontype)) {
                                BaseField basefield = (BaseField)collectionobject;
                                collectionlist.add(basefield.get());
                            }
                            
                            // save ItemStack in the Collection as Map<String,Object>
                            else if(ItemStack.class.isAssignableFrom(collectiontype)) {
                                ItemStack itemstack = (ItemStack)collectionobject;
                                collectionlist.add(itemstack.serialize());
                            }
                            
                            // save String in the Collection as String
                            else if(collectiontype == String.class) {
                                collectionlist.add(collectionobject);
                            }
                            
                            // save everything else with method valueOf(String) in the Collection as String
                            else {
                                try {
                                    if(collectiontype.getMethod("valueOf", String.class) != null) {
                                        collectionlist.add(collectionobject.toString());
                                    }
                                } catch(NoSuchMethodException nsme) {
                                    logger.log(Level.SEVERE, String.format("%s:%s collection type %s has no config implementation",
                                        clazz.getCanonicalName(), field.getName(), collectiontype.getName()
                                    ));
                                }
                            }
                        }
                    
                        // save the collectionlist into the sub YamlConfiguration
                        subyaml.set(DATA_KEY, collectionlist);
                    }
                    
                    // save the sub YamlConfiguration into the return YamlConfiguration
                    config.set(field.getName(), subyaml);
                }
                
                // check for saving a Map type as a MemorySection
                else if(Map.class.isAssignableFrom(field.getType())) {
                    // get object as a Map
                    Map<Object, Object> map = (Map<Object, Object>)object;
                    
                    // make a sub YamlConfiguration object
                    YamlConfiguration subyaml = new YamlConfiguration();
                    
                    // set the type of the collection since we change it to list
                    subyaml.set(TYPE_KEY, field.getType().getCanonicalName());
                    
                    // make a YamlConfiguration to save the data in
                    YamlConfiguration mapyaml = new YamlConfiguration();
                    
                    // make sure the map has elements in it
                    if(map.size() > 0) {
                        // get the key type inside of the collection
                        Class<?> mapkeytype = (Class<?>)((ParameterizedType)field.getGenericType()).getActualTypeArguments()[0];
                        
                        // get the value type inside of the collection
                        Class<?> mapvaluetype = (Class<?>)((ParameterizedType)field.getGenericType()).getActualTypeArguments()[1];
                        
                        // move the data over to the mapyaml
                        for(Map.Entry<Object, Object> entry : map.entrySet()) {
                            // get the key and value
                            Object objectkey = entry.getKey();
                            Object objectvalue = entry.getValue();
                            
                            /* get the key for the mapyaml */
                            // get the Object key as a String
                            String key = objectkey.toString();
                            
                            // get the BaseField key as a String
                            if(BaseField.class.isAssignableFrom(mapkeytype)) {
                                BaseField basefield = (BaseField)objectkey;
                                key = basefield.get();
                            }
                            
                            // get the String key as a String
                            else if(mapkeytype == String.class) {
                                key = (String) objectkey;
                            }
                            
                            /* save the value into the mapyaml */
                            // save BasicData in the Map as YamlConfiguration
                            if(BasicData.class.isAssignableFrom(mapvaluetype)) {
                                BasicData basicdata = (BasicData)objectvalue;
                                mapyaml.set(key, basicdata.getConfig(logger, mapvaluetype));
                            }
                            
                            // save BaseField in the Map as String
                            else if(BaseField.class.isAssignableFrom(mapvaluetype)) {
                                BaseField basefield = (BaseField)objectvalue;
                                mapyaml.set(key, basefield.get());
                            }
                            
                            // save ItemStack in the Map as Map<String,Object>
                            else if(ItemStack.class.isAssignableFrom(mapvaluetype)) {
                                ItemStack stack = (ItemStack)objectvalue;
                                mapyaml.set(key, stack.serialize());
                            }
                            
                            // save String in the Map as String
                            else if(mapvaluetype == String.class) {
                                mapyaml.set(key, objectvalue);
                            }
                            
                            // save everything else with method valueOf(String) in the Map as String
                            else {
                                try {
                                    if(mapvaluetype.getMethod("valueOf", String.class) != null) {
                                        mapyaml.set(key, objectvalue.toString());
                                    }
                                } catch(NoSuchMethodException nsme) {
                                    logger.log(Level.SEVERE, String.format("%s:%s map type %s has no config implementation",
                                        clazz.getCanonicalName(), field.getName(), mapvaluetype.getName()
                                    ));
                                }
                            }
                        }
                        
                        // save the mapyaml into the sub YamlConfiguration
                        subyaml.set(DATA_KEY, mapyaml);

                        // save the sub YamlConfigutation into the return YamlConfiguration
                        config.set(field.getName(), subyaml);
                    }
                }
                
                // check for saving a BasicData as a YamlConfiguration
                else if(BasicData.class.isAssignableFrom(field.getType())) {
                    BasicData basicdata = (BasicData)object;
                    config.set(field.getName(), basicdata.getConfig(logger, field.getType()));
                }
                
                // check for saving a BaseField as a String
                else if(BaseField.class.isAssignableFrom(field.getType())) {
                    BaseField basefield = (BaseField)object;
                    config.set(field.getName(), basefield.get());
                }
                
                // if data does not adhere to any of the above, just try to save it
                else {
                    config.set(field.getName(), object);
                }
            }
            
            // move up to the super class
            clazz = clazz.getSuperclass();
        }
        
        return config;
    }
    
    public static BasicData loadConfig(Logger logger, Class clazz, ConfigurationSection config) {
        BasicData data = null;
        
        // if the configuration has the type key we need to reget the class type
        if(config.contains(TYPE_KEY)) {
            String classname = config.getString(TYPE_KEY);
            try {
                clazz = Class.forName(classname);
            } catch(ClassNotFoundException cnfe) {
                logger.log(Level.SEVERE, String.format("%s could not be found or was not loaded before this",
                    classname
                ));
                return null;
            }
        }
        
        // try to make an instance of the data type
        try {
            data = (BasicData)clazz.getConstructor().newInstance();
        } catch(NoSuchMethodException nsme) {
            logger.log(Level.SEVERE, String.format("%s has no default Constructor",
                clazz.getCanonicalName()
            ));
        } catch(InstantiationException ie) {
            logger.log(Level.SEVERE, String.format("%s could not be instantiated",
                clazz.getCanonicalName()
            ));
        } catch(IllegalAccessException iae) {
            logger.log(Level.SEVERE, String.format("%s cannot access default Constructor",
                clazz.getCanonicalName()
            ));
        } catch(InvocationTargetException ite) {
            logger.log(Level.SEVERE, String.format("Could not construct instance of %s",
                clazz.getCanonicalName()
            ));
        }
        
        // data null means it was not constructed
        if(data == null) {
            return null;
        }
        
        // keep getting fields until you hit the BasicData class
        // The BasicData class has no data fields and is the base of all data
        while(clazz != BasicData.class) {
            // get declared fields for the current class
            for(Field field : clazz.getDeclaredFields()) {
                // static and transient fields are not saved/loaded
                if(Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
                    continue;
                }
                
                // don't try to load anything not in the config
                if(!config.contains(field.getName())) {
                    continue;
                }
                
                // make the field accessible to YamlSaver
                field.setAccessible(true);
                
                // check for loading an Enumeration from a String type
                if(isFieldEnum(field)) {
                    // get the raw String the Enumeration was saved as
                    String objectstring = config.getString(field.getName());
                    
                    // using Object since we don't have any better way to do this
                    Object object = Enum.valueOf((Class)field.getType(), objectstring);
                    
                    // attempt to set the field on the data
                    try {
                        field.set(data, object);
                    } catch(IllegalAccessException iae) {
                        logger.log(Level.SEVERE, String.format("%s could not set Enumeration %s value %s",
                            clazz.getCanonicalName(), field.getName(), objectstring
                        ));
                    }
                }
                
                // check for loading an ItemStack from a Map<String,Object> type
                else if(ItemStack.class.isAssignableFrom(field.getType())) {
                    // get the ItemStack from the Map<String,Object>
                    ItemStack stack = ItemStack.deserialize(config.getConfigurationSection(field.getName()).getValues(true));
                    
                    // attempt to set the field on the data
                    try {
                        field.set(data, stack);
                    } catch(IllegalAccessException iae) {
                        logger.log(Level.SEVERE, String.format("%s cound not set ItemStack %s",
                            clazz.getCanonicalName(), field.getName()
                        ));
                    }
                }
                
                // check for loading a Collection from a List<?> type
                else if(Collection.class.isAssignableFrom(field.getType())) {
                    // get the ConfigurationSection for this Collection
                    ConfigurationSection collectionsection = config.getConfigurationSection(field.getName());
                    
                    // get the raw Collection type string
                    String actualfieldtypestring = collectionsection.getString(TYPE_KEY);
                    
                    // get the type of the Collection
                    Class<?> acutalfieldtype = null;
                    try {
                        acutalfieldtype = Class.forName(actualfieldtypestring);
                    } catch(ClassNotFoundException cnfe) {
                        logger.log(Level.SEVERE, String.format("Collection %s could not be found or was not loaded before this",
                            actualfieldtypestring
                        ));
                        continue;
                    }
                    
                    // try to make an instance of the Collection type
                    Collection<Object> collection = null;
                    try {
                        collection = (Collection<Object>)acutalfieldtype.getConstructor().newInstance();
                    } catch(NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException e) {
                        logger.log(Level.SEVERE, String.format("Collection %s has no default Constructor",
                            actualfieldtypestring
                        ));
                        continue;
                    }
                    
                    // go through and load all of the data in the collection
                    if(collectionsection.contains(DATA_KEY)) {
                        // get the type inside of the collection
                        Class<?> collectiontype = (Class<?>)((ParameterizedType)field.getGenericType()).getActualTypeArguments()[0];

                        for(Object collectionobject : collectionsection.getList(DATA_KEY)) {
                            // load BasicData to the Collection from ConfigurationSection
                            if(BasicData.class.isAssignableFrom(collectiontype)) {
                                // make a YamlConfiguration to load from
                                YamlConfiguration yaml = convert((Map<String,Object>)collectionobject);
                                
                                // get the BasicData object
                                BasicData basicdata = BasicData.loadConfig(logger, collectiontype, yaml);
                                collection.add(basicdata);
                            }
                            
                            // load BaseField to the Collection from String
                            else if(BaseField.class.isAssignableFrom(collectiontype)) {
                                // get the raw String the BaseField was saved as
                                String fieldstring = (String)collectionobject;

                                // make an instance of the BaseField type
                                BaseField basefield = null;
                                try {
                                    basefield = (BaseField)collectiontype.getConstructor().newInstance();
                                } catch(NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException e) {
                                    logger.log(Level.SEVERE, String.format("BaseField %s has no default Constructor",
                                        collectiontype.getCanonicalName()
                                    ));
                                    continue;
                                }

                                // set the field data
                                basefield.set(fieldstring);
                                collection.add(basefield);
                            }
                            
                            // load ItemStack to the collection from Map<String,Object>
                            else if(ItemStack.class.isAssignableFrom(collectiontype)) {
                                ItemStack stack = ItemStack.deserialize((Map<String,Object>)collectionobject);
                                collection.add(stack);
                            }
                            
                            // load String to the collection from String
                            else if(collectiontype == String.class) {
                                collection.add(collectionobject);
                            }
                            
                            // load everything else with method valueOf(String) to the collection from String
                            else {
                                String objectstring = (String)collectionobject;
                                try {
                                    if(collectiontype.getMethod("valueOf", String.class) != null) {
                                        Object object = collectiontype.getMethod("valueOf", String.class).invoke(null, objectstring);
                                        collection.add(object);
                                    }
                                } catch(NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
                                    logger.log(Level.SEVERE, String.format("%s:%s collection type %s has no config implementation",
                                        clazz.getCanonicalName(), actualfieldtypestring, collectiontype.getName()
                                    ));
                                }
                            }
                        }
                    }
                    
                    // attempt to set the field on the data
                    try {
                        field.set(data, collection);
                    } catch(IllegalAccessException iae) {
                        logger.log(Level.SEVERE, String.format("%s could not set Collection %s",
                            clazz.getCanonicalName(), field.getName()
                        ));
                    }
                }
                
                // check for loading a Map from a ConfigurationSection type
                else if(Map.class.isAssignableFrom(field.getType())) {
                    // get the ConfigurationSection for this Map
                    ConfigurationSection collectionsection = config.getConfigurationSection(field.getName());
                    
                    // get the raw Map type string
                    String actualfieldtypestring = collectionsection.getString(TYPE_KEY);
                    
                    // get the type of the Map
                    Class<?> acutalfieldtype = null;
                    try {
                        acutalfieldtype = Class.forName(actualfieldtypestring);
                    } catch(ClassNotFoundException cnfe) {
                        logger.log(Level.SEVERE, String.format("Map %s could not be found or was not loaded before this",
                            actualfieldtypestring
                        ));
                        continue;
                    }
                    
                    // try to make an instance of the Map type
                    Map<Object,Object> map = null;
                    try {
                        map = (Map<Object,Object>)acutalfieldtype.getConstructor().newInstance();
                    } catch(NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException e) {
                        logger.log(Level.SEVERE, String.format("Map %s has no default Constructor",
                            actualfieldtypestring
                        ));
                        continue;
                    }
                    
                    // only load data into the Map if it has data
                    if(collectionsection.contains(DATA_KEY)) {
                        // get ConfigurationSection for the Map data
                        ConfigurationSection datasection = collectionsection.getConfigurationSection(DATA_KEY);
                        
                        // get the key type inside of the Map
                        Class<?> mapkeytype = (Class<?>)((ParameterizedType)field.getGenericType()).getActualTypeArguments()[0];
                        
                        // get the value type inside of the Map data
                        Class<?> mapvaluetype = (Class<?>)((ParameterizedType)field.getGenericType()).getActualTypeArguments()[1];
                        
                        // load all data from the datasection into the Map
                        for(String keystring : datasection.getKeys(false)) {
                            // the key and object
                            Object key = null;
                            Object value = null;
                            
                            /* get the key object for the Map */
                            // get the key as a String
                            if(String.class.isAssignableFrom(mapkeytype)) {
                                key = keystring;
                            }
                            
                            // get the key as a BaseField
                            else if(BaseField.class.isAssignableFrom(mapkeytype)) {
                                BaseField basefield = null;
                                try {
                                    basefield = (BaseField)mapkeytype.getConstructor().newInstance();
                                } catch(NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException e) {
                                    logger.log(Level.SEVERE, String.format("BaseField %s has no default Constructor",
                                        mapkeytype.getCanonicalName()
                                    ));
                                    continue;
                                }
                                
                                basefield.set(keystring);
                                key = basefield;
                            }
                            
                            // get the key as anything with a valueof static function
                            else {
                                try {
                                    if(mapkeytype.getMethod("valueOf", String.class) != null) {
                                        key = mapkeytype.getMethod("valueOf", String.class).invoke(null, keystring);
                                    }
                                } catch(NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
                                    logger.log(Level.SEVERE, String.format("%s:%s map key type %s has no config implementation",
                                        clazz.getCanonicalName(), actualfieldtypestring, mapvaluetype.getName()
                                    ));
                                    continue;
                                }
                            }
                            
                            /* get the value object for the Map */
                            // load BasicData to the Map from ConfigurationSection
                            if(BasicData.class.isAssignableFrom(mapvaluetype)) {
                                value = BasicData.loadConfig(logger, mapvaluetype, datasection.getConfigurationSection(keystring));
                            }
                            
                            // load BaseField to the Map from String
                            else if(BaseField.class.isAssignableFrom(mapvaluetype)) {
                                // get the raw String the BaseField was saved as
                                String fieldstring = datasection.getString(keystring);
                                
                                // make an instance of the BaseField type
                                BaseField basefield = null;
                                try {
                                    basefield = (BaseField)mapvaluetype.getConstructor().newInstance();
                                } catch(NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException e) {
                                    logger.log(Level.SEVERE, String.format("BaseField %s has no default Constructor",
                                        mapkeytype.getCanonicalName()
                                    ));
                                    continue;
                                }
                                
                                // set the field data
                                basefield.set(fieldstring);
                                value = basefield;
                            }
                            
                            // load ItemStack to the Map from Map<String,Object>
                            else if(ItemStack.class.isAssignableFrom(mapvaluetype)) {
                                value = ItemStack.deserialize(datasection.getValues(true));
                            }
                            
                            // load String to the Map from String
                            else if(mapvaluetype == String.class) {
                                value = datasection.getString(keystring);
                            }
                            
                            // load everything else with method valueOf(String) to the Map from String
                            else {
                                String valuestring = datasection.getString(keystring);
                                try {
                                    if(mapvaluetype.getMethod("valueOf", String.class) != null) {
                                        value = mapvaluetype.getMethod("valueOf", String.class).invoke(null, valuestring);
                                    }
                                } catch(NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
                                    logger.log(Level.SEVERE, String.format("%s:%s map value type %s has no config implementation",
                                        clazz.getCanonicalName(), actualfieldtypestring, mapvaluetype.getName()
                                    ));
                                }
                            }
                            
                            // put the key/value into the Map
                            if(key != null && value != null) {
                                map.put(key, value);
                            }
                        }
                    }
                    
                    // attempt to set the field on the data
                    try {
                        field.set(data, map);
                    } catch(IllegalAccessException iae) {
                        logger.log(Level.SEVERE, String.format("%s could not set Map %s",
                            clazz.getCanonicalName(), field.getName()
                        ));
                    }
                }
                
                // check for loading a BasicData from a ConfigurationSection type
                else if(BasicData.class.isAssignableFrom(field.getType())) {
                    // if the field is pointing at a map instead of ConfigurationSection convert it
                    if(config.get(field.getName()) instanceof Map) {
                        Map<String,Object> mapping = (Map<String,Object>)config.get(field.getName());
                        YamlConfiguration yaml = new YamlConfiguration();
                        
                        for(Map.Entry<String,Object> entry : mapping.entrySet()) {
                            yaml.set(entry.getKey(), entry.getValue());
                        }
                        config.set(field.getName(), yaml);
                    }
                    
                    // get the BasicData from the ConfigurationSection
                    BasicData basicdata = BasicData.loadConfig(logger, field.getType(), config.getConfigurationSection(field.getName()));
                    
                    // attempt to set the field on the data
                    try {
                        field.set(data, basicdata);
                    } catch(IllegalAccessException iae) {
                        logger.log(Level.SEVERE, String.format("%s could not set BasicData %s",
                            clazz.getCanonicalName(), field.getName()
                        ));
                    }
                }
                
                // check for loading a BaseField from a String type
                else if(BaseField.class.isAssignableFrom(field.getType())) {
                    // get the raw String the BaseField was saved as
                    String fieldstring = config.getString(field.getName());
                    
                    // make an instance of the BaseField type
                    BaseField basefield = null;
                    try {
                        basefield = (BaseField)field.getType().getConstructor().newInstance();
                    } catch(NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException e) {
                        logger.log(Level.SEVERE, String.format("BaseField %s has no default Constructor",
                            field.getType().getCanonicalName()
                        ));
                        continue;
                    }
                    
                    // set the field data
                    basefield.set(fieldstring);
                    
                    // attempt to set the field on the data
                    try {
                        field.set(data, basefield);
                    } catch(IllegalAccessException iae) {
                        logger.log(Level.SEVERE, String.format("%s could not set BaseField %s",
                            clazz.getCanonicalName(), field.getName()
                        ));
                    }
                }
                
                // if data does not adhere to any of the above, just try to load it
                else {
                    try {
                        field.set(data, config.get(field.getName()));
                    } catch(IllegalAccessException iae) {
                        logger.log(Level.SEVERE, String.format("%s could not set %s",
                            clazz.getCanonicalName(), field.getName()
                        ));
                    }
                }
            }
            
            // move up to the super class
            clazz = clazz.getSuperclass();
        }
        
        return data;
    }
}
