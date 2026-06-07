package com.example.cliniq.agent;

import com.example.cliniq.config.JadeRuntimeManager;
import jade.wrapper.AgentController;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "cliniq.jade", name = "enabled", havingValue = "true", matchIfMissing = true)
public class JadeAgentBootstrap implements ApplicationRunner {

    private final JadeRuntimeManager runtimeManager;

    public JadeAgentBootstrap(JadeRuntimeManager runtimeManager) {
        this.runtimeManager = runtimeManager;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        AgentController intake = runtimeManager.getMainContainer()
                .createNewAgent(AgentNames.INTAKE, SymptomIntakeAgent.class.getName(), new Object[0]);
        AgentController reasoner = runtimeManager.getMainContainer()
                .createNewAgent(AgentNames.REASONER, OntologyReasonerAgent.class.getName(), new Object[0]);
        AgentController referral = runtimeManager.getMainContainer()
                .createNewAgent(AgentNames.REFERRAL, ReferralAgent.class.getName(), new Object[0]);

        intake.start();
        reasoner.start();
        referral.start();

        System.out.println("JADE agents started: " + AgentNames.INTAKE + ", " + AgentNames.REASONER + ", " + AgentNames.REFERRAL);
    }
}
