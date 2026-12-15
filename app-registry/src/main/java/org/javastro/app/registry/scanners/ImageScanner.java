package org.javastro.app.registry.scanners;

/**
 * Defines a component capable of scanning a container image and returning the scan result.
 *
 * Implementations may use local or remote scanning tools and may return the scanner-specific
 * output format.
 */
public interface ImageScanner {

    String scan(String image) throws Exception;
}
