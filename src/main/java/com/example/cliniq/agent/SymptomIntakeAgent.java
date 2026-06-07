package com.example.cliniq.agent;

import com.example.cliniq.config.SpringContext;
import com.example.cliniq.domain.DiagnosisRequestDto;
import com.example.cliniq.domain.NormalizedSymptomsDto;
import com.example.cliniq.ontology.OntologyKnowledgeBase;
import com.example.cliniq.service.DiagnosisRequestQueue;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.TickerBehaviour;
import jade.lang.acl.ACLMessage;

public class SymptomIntakeAgent extends Agent {

    private transient OntologyKnowledgeBase knowledgeBase;
    private transient JadeMessageCodec codec;
    private transient DiagnosisRequestQueue requestQueue;

    @Override
    protected void setup() {
        knowledgeBase = SpringContext.getBean(OntologyKnowledgeBase.class);
        codec = SpringContext.getBean(JadeMessageCodec.class);
        requestQueue = SpringContext.getBean(DiagnosisRequestQueue.class);

        addBehaviour(new TickerBehaviour(this, 250) {
            @Override
            protected void onTick() {
                DiagnosisRequestDto queuedRequest;
                while ((queuedRequest = requestQueue.poll()) != null) {
                    handleRequest(queuedRequest);
                }

                ACLMessage message;
                while ((message = receive()) != null) {
                    if (message.getPerformative() == ACLMessage.REQUEST) {
                        handleRequest(codec.read(message.getContent(), DiagnosisRequestDto.class));
                    }
                }
            }
        });
    }

    private void handleRequest(DiagnosisRequestDto request) {
        NormalizedSymptomsDto normalized = new NormalizedSymptomsDto(
                request.conversationId(),
                knowledgeBase.normalizeSymptoms(request.symptoms()).stream().toList()
        );
        sendToReasoner(normalized);
    }

    private void sendToReasoner(NormalizedSymptomsDto normalizedSymptoms) {
        ACLMessage message = new ACLMessage(ACLMessage.REQUEST);
        message.addReceiver(new AID(AgentNames.REASONER, AID.ISLOCALNAME));
        message.setConversationId(normalizedSymptoms.conversationId());
        message.setLanguage("JSON");
        message.setContent(codec.write(normalizedSymptoms));
        send(message);
    }
}
