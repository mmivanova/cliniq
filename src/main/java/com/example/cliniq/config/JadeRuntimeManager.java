package com.example.cliniq.config;

import jade.core.Runtime;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.wrapper.ContainerController;

@Component
@ConditionalOnProperty(prefix = "cliniq.jade", name = "enabled", havingValue = "true", matchIfMissing = true)
public class JadeRuntimeManager {

    private ContainerController mainContainer;

    @PostConstruct
    void start() {
        Runtime runtime = Runtime.instance();
        Profile profile = new ProfileImpl();
        profile.setParameter(Profile.GUI, "false");
        mainContainer = runtime.createMainContainer(profile);
    }

    public ContainerController getMainContainer() {
        return mainContainer;
    }

    @PreDestroy
    void shutdown() {
        if (mainContainer == null) {
            return;
        }
        try {
            mainContainer.kill();
        } catch (Exception ignored) {
            // The container can already be stopping during shutdown.
        }
    }
}
