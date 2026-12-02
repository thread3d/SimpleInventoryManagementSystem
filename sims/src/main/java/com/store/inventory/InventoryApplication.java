package com.store.inventory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.shell.command.annotation.CommandScan;

/**
 * Application entry point. Starts the Spring context, which wires up the
 * REST API, the repository layer and the interactive command-line shell.
 */
@SpringBootApplication
@CommandScan(basePackages = "com.store.inventory.cli")
public class InventoryApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryApplication.class, args);
    }
}
