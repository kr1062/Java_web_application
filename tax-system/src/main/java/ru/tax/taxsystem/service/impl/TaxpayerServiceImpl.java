package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.*;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.exception.InnAlreadyExistsException;
import ru.tax.taxsystem.mapper.TaxpayerMapper;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.service.TaxpayerService;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaxpayerServiceImpl implements TaxpayerService {
    private final TaxpayerRepository taxpayerRepository;
    private final TaxpayerMapper taxpayerMapper;

    @Transactional
    @Override
    public TaxpayerResponse save(TaxpayerRequest request) {
        if (taxpayerRepository.existsByInn(request.getInn())) {
            throw new InnAlreadyExistsException("Taxpayer with INN " + request.getInn() + " already exists");
        }
        Taxpayer taxpayer = new Taxpayer();
        taxpayer.setInn(request.getInn());
        taxpayer.setKpp(request.getKpp());
        taxpayer.setOgrn(request.getOgrn());
        taxpayer.setName(request.getName());
        taxpayer.setTaxpayerType(request.getTaxpayerType());
        taxpayer.setAddress(request.getAddress());
        taxpayer.setPhone(request.getPhone());
        taxpayer.setEmail(request.getEmail());
        taxpayer.setRegistrationDate(request.getRegistrationDate());
        taxpayer.setTaxInspectorateCode(request.getTaxInspectorateCode());
        return taxpayerMapper.toResponse(taxpayerRepository.save(taxpayer));
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerFullResponse findById(Long id) {
        return taxpayerMapper.toFullResponse(getById(id));
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerResponseList findAll() {
        return taxpayerMapper.toResponseList(taxpayerRepository.findAll());
    }

    @Transactional
    @Override
    public TaxpayerResponse update(Long id, TaxpayerRequest request) {
        Taxpayer existing = getById(id);

        if (request.getInn() != null && !request.getInn().equals(existing.getInn())) {
            if (taxpayerRepository.existsByInn(request.getInn())) {
                throw new InnAlreadyExistsException("Taxpayer with INN " + request.getInn() + " already exists");
            }
            existing.setInn(request.getInn());
        }

        existing.setName(request.getName());
        existing.setAddress(request.getAddress());
        existing.setPhone(request.getPhone());
        existing.setEmail(request.getEmail());
        existing.setKpp(request.getKpp());
        existing.setOgrn(request.getOgrn());
        return taxpayerMapper.toResponse(taxpayerRepository.save(existing));
    }

    @Override
    public void deleteById(Long id) {
        taxpayerRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerResponseList search(String query) {
        if (query == null || query.trim().isEmpty()) {
            return taxpayerMapper.toResponseList(taxpayerRepository.findAll());
        }
        String term = query.trim();
        List<Taxpayer> result = taxpayerRepository.findByNameContainingIgnoreCaseOrInnContaining(term, term);
        return taxpayerMapper.toResponseList(result);
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerResponseList findByType(String type) {
        return taxpayerMapper.toResponseList(taxpayerRepository.findByTaxpayerType(type));
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerResponseList findMyTaxpayer(String email) {
        return taxpayerRepository.findByUserEmail(email)
                .map(taxpayer -> taxpayerMapper.toResponseList(List.of(taxpayer)))
                .orElseGet(() -> taxpayerMapper.toResponseList(List.of()));
    }

    private Taxpayer getById(Long id) {
        return taxpayerRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Taxpayer with ID " + id + " not found"));
    }
}