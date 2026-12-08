package com.sunbreathingcode.patient_service.controller;

import com.sunbreathingcode.patient_service.dto.PatientRequestDTO;
import com.sunbreathingcode.patient_service.dto.PatientResponseDTO;
import com.sunbreathingcode.patient_service.dto.validators.CreatePatientValidationGroup;
import com.sunbreathingcode.patient_service.model.Patient;
import com.sunbreathingcode.patient_service.service.PatientService;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/patients")
@AllArgsConstructor
public class PatientController {

    private final PatientService patientService;

    @GetMapping
    public ResponseEntity<List<PatientResponseDTO>> getPatients() {
        List<PatientResponseDTO> patients = patientService.getPatients();
        return ResponseEntity.ok().body(patients);
    }

    @PostMapping
    public ResponseEntity<PatientResponseDTO> createPatient(@Validated({Default.class, CreatePatientValidationGroup.class}) @RequestBody PatientRequestDTO requestDTO) {
        PatientResponseDTO responseDTO = patientService.createPatient(requestDTO);
        return ResponseEntity.ok().body(responseDTO);
    }

    @PutMapping("/{id}")
    public ResponseEntity<PatientResponseDTO> updatePatient(@PathVariable UUID id,@Validated({Default.class}) @RequestBody PatientRequestDTO requestDTO) {
        PatientResponseDTO patientResponseDTO = patientService.updatePatient(id, requestDTO);
        return ResponseEntity.ok().body(patientResponseDTO);
    }
}
