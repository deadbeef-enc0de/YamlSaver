package net.mctitan.data;

public interface BaseField {
    /** gets the representation of the field as a string */
    public String get();
    
    /** sets the field from the string representation */
    public void set(String data);
}
