package com.store.inventory.cli;

import org.jline.utils.AttributedString;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.shell.jline.PromptProvider;

/**
 * Spring Shell configuration. Commands themselves are discovered through
 * {@code @CommandScan} on the application class.
 */
@Configuration
public class InventoryShellConfiguration {

    /**
     * Defines the prompt shown by the interactive shell.
     */
    @Bean
    public PromptProvider promptProvider() {
        return () -> new AttributedString("inventory> ");
    }
}
