package net.mctitan.data;

public class BaseData extends BasicData {
    transient protected String plugin;
    public UUID uuid;
    
    protected BaseData(UUID uuid) {
        this.uuid = uuid;
    }
    
    protected BaseData() {
        this(new UUID());
    }
    
    protected BaseData(String uuid) {
        this(java.util.UUID.fromString(uuid));
    }
    
    protected BaseData(java.util.UUID uuid) {
        this(new UUID(uuid));
    }
    
    @Override
    public final int hashCode() {
        return uuid.hashCode();
    }
    
    @Override
    public final boolean equals(Object o) {
        if(!(o instanceof BaseData))
            return false;
        
        BaseData other = (BaseData)o;
        return this.uuid.equals(other.uuid);
    }
}
