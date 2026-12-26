package de.oliver.fancyholograms.api.data;

public interface YamlData {

    /**
     * Reads data from a YAML section.
     *
     * @param section the section to read from
     * @param name    the hologram name
     * @return true if successfully read
     */
    boolean read(YamlSection section, String name);

    /**
     * Writes data into a YAML section.
     *
     * @param section the section to write to
     * @param name    the hologram name
     * @return true if successfully written
     */
    boolean write(YamlSection section, String name);
}
