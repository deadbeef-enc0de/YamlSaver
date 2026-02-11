package net.mctitan.data;

public class UUID implements BaseField {
    java.util.UUID uuid;
    
    public UUID() {
        this.uuid = java.util.UUID.randomUUID();
    }
    
    public UUID(String uuid) {
        this.uuid = java.util.UUID.fromString(uuid);
    }
    
    public UUID(java.util.UUID uuid) {
        if(uuid == null) {
            throw new NullPointerException();
        }
        this.uuid = uuid;
    }
    
    public UUID(UUID uuid) {
        this.uuid = java.util.UUID.fromString(uuid.get());
    }
    
    public java.util.UUID uuid() {
        return this.uuid;
    }
    
    @Override
    public boolean equals(Object obj) {
        if(!(obj instanceof UUID))
            return false;
        
        UUID other = (UUID)obj;
        return this.uuid.equals(other.uuid);
    }
    
    @Override
    public int hashCode() {
        return this.uuid.hashCode();
    }
    
    @Override
    public String toString() {
        return get();
    }
    
    @Override
    public String get() {
        return uuid.toString();
    }
    
    @Override
    public void set(String data) {
        this.uuid = java.util.UUID.fromString(data);
    }
}
