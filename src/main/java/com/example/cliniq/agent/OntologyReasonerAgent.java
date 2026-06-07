package com.example.cliniq.agent;

import com.example.cliniq.config.SpringContext;
import com.example.cliniq.domain.CandidateSummaryDto;
import com.example.cliniq.domain.DiagnosisRequestDto;
import com.example.cliniq.domain.NormalizedSymptomsDto;
import com.example.cliniq.ontology.OntologyDiagnosisEngine;
import java.util.List;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;

public class OntologyReasonerAgent extends Agent {

    private transient OntologyDiagnosisEngine diagnosisEngine;
    private transient JadeMessageCodec codec;

    @Override
    protected void setup() {
        diagnosisEngine = SpringContext.getBean(OntologyDiagnosisEngine.class);
        codec = SpringContext.getBean(JadeMessageCodec.class);

        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage message = receive();
                if (message == null) {
                    block();
                    return;
                }
                if (message.getPerformative() == ACLMessage.REQUEST) {
                    NormalizedSymptomsDto normalized = codec.read(message.getContent(), NormalizedSymptomsDto.class);
                    CandidateSummaryDto summary = diagnosisEngine.evaluate(new DiagnosisRequestDto(
                            normalized.conversationId(),
                            normalized.symptoms()
                    ));
                    sendToReferral(summary);
                }
            }
        });
    }

    private void sendToReferral(CandidateSummaryDto summary) {
        ACLMessage message = new ACLMessage(ACLMessage.PROPOSE);
        message.addReceiver(new AID(AgentNames.REFERRAL, AID.ISLOCALNAME));
        message.setConversationId(summary.conversationId());
        message.setLanguage("JSON");
        message.setContent(codec.write(summary));
        send(message);
    }
}
