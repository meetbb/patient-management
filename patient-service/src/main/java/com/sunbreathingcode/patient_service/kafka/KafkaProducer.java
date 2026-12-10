package com.sunbreathingcode.patient_service.kafka;

import com.sunbreathingcode.patient_service.model.Patient;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import patient.events.PatientEvent;

@Slf4j
@Service
@AllArgsConstructor
public class KafkaProducer {
    private final KafkaTemplate<String, byte[]> kafkaTemplate;

    public void sendEvent(Patient patient) {
        PatientEvent event = PatientEvent.newBuilder().setPatientId(patient.getId().toString()).setName(patient.getName()).setEmail(patient.getEmail()).setEventType("PATIENT_CREATED").build();
        try {
            kafkaTemplate.send("patients", event.toByteArray()).whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Error sending PatientCreated event: {}", event, ex);
                } else {
                    log.info("Sent PatientCreated event for patientId: {} to partition {} at offset {}",
                            event.getPatientId(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                }
            });
        } catch (Exception e) {
            log.error("Error sending PatientCreated event: {}", event, e);
        }
    }
}
