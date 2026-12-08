package com.sunbreathingcode.patient_service.service;

import com.sunbreathingcode.patient_service.dto.PatientRequestDTO;
import com.sunbreathingcode.patient_service.dto.PatientResponseDTO;
import com.sunbreathingcode.patient_service.mapper.PatientMapper;
import com.sunbreathingcode.patient_service.model.Patient;
import com.sunbreathingcode.patient_service.repository.PatientRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@AllArgsConstructor
public class PatientService {
    private PatientRepository patientRepository;

    public List<PatientResponseDTO> getPatients() {
        List<Patient> patients = patientRepository.findAll();
        return patients.stream().map(PatientMapper::toModel).toList();
    }

    public PatientResponseDTO createPatient(PatientRequestDTO patientRequestDTO) {
        Patient newPatient = patientRepository.save(PatientMapper.toModel(patientRequestDTO));
        return PatientMapper.toModel(newPatient);
    }
}
