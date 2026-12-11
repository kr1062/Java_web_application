package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.TaxpayerFullResponse;
import ru.tax.taxsystem.dto.TaxpayerRequest;
import ru.tax.taxsystem.dto.TaxpayerResponse;
import ru.tax.taxsystem.dto.TaxpayerResponseList;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.exception.InnAlreadyExistsException;
import ru.tax.taxsystem.mapper.TaxpayerMapper;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.service.TaxpayerService;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaxpayerServiceImpl implements TaxpayerService {
    private final TaxpayerRepository taxpayerRepository;
    private final TaxpayerMapper taxpayerMapper;

    @Transactional
    @Override
    public TaxpayerResponse save(TaxpayerRequest request) {
        if (taxpayerRepository.existsByInn(request.getInn())) {
            throw new InnAlreadyExistsException("Налогоплательщик с ИНН " + request.getInn() + " уже существует");
        }
        Taxpayer taxpayer = new Taxpayer();
        taxpayer.setInn(request.getInn());
        apply(taxpayer, request);
        Taxpayer saved = taxpayerRepository.save(taxpayer);
        log.info("Добавлен налогоплательщик id={}, ИНН {}", saved.getId(), saved.getInn());
        return taxpayerMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerFullResponse findById(Long id) {
        return taxpayerMapper.toFullResponse(getById(id));
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerResponseList findAll() {
        return taxpayerMapper.toResponseList(sorted(taxpayerRepository.findAll()));
    }

    @Transactional
    @Override
    public TaxpayerResponse update(Long id, TaxpayerRequest request) {
        Taxpayer existing = getById(id);

        if (request.getInn() != null && !request.getInn().equals(existing.getInn())) {
            if (taxpayerRepository.existsByInn(request.getInn())) {
                throw new InnAlreadyExistsException("Налогоплательщик с ИНН " + request.getInn() + " уже существует");
            }
            existing.setInn(request.getInn());
        }
        apply(existing, request);
        existing.setUpdatedAt(LocalDateTime.now());
        log.info("Изменены данные налогоплательщика id={}", id);
        return taxpayerMapper.toResponse(taxpayerRepository.save(existing));
    }

    @Transactional
    @Override
    public void deleteById(Long id) {
        Taxpayer taxpayer = getById(id);
        taxpayerRepository.delete(taxpayer);
        log.info("Удалён налогоплательщик id={}, ИНН {}", id, taxpayer.getInn());
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerResponseList search(String query, String type) {
        String term = query == null ? "" : query.trim();
        List<Taxpayer> result = term.isEmpty()
                ? taxpayerRepository.findAll()
                : taxpayerRepository.findByNameContainingIgnoreCaseOrInnContaining(term, term);
        if (type != null && !type.isBlank()) {
            result = result.stream().filter(t -> type.equals(t.getTaxpayerType())).toList();
        }
        return taxpayerMapper.toResponseList(sorted(result));
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerResponseList findByType(String type) {
        return taxpayerMapper.toResponseList(sorted(taxpayerRepository.findByTaxpayerType(type)));
    }

    @Transactional(readOnly = true)
    @Override
    public TaxpayerResponseList findMyTaxpayer(String email) {
        return taxpayerRepository.findByUserEmail(email)
                .map(taxpayer -> taxpayerMapper.toResponseList(List.of(taxpayer)))
                .orElseGet(() -> taxpayerMapper.toResponseList(List.of()));
    }

    private void apply(Taxpayer target, TaxpayerRequest request) {
        target.setName(request.getName().trim());
        target.setTaxpayerType(request.getTaxpayerType());
        target.setKpp(blankToNull(request.getKpp()));
        target.setOgrn(blankToNull(request.getOgrn()));
        target.setAddress(blankToNull(request.getAddress()));
        target.setPhone(blankToNull(request.getPhone()));
        target.setEmail(blankToNull(request.getEmail()));
        target.setRegistrationDate(request.getRegistrationDate());
        target.setTaxInspectorateCode(blankToNull(request.getTaxInspectorateCode()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static List<Taxpayer> sorted(List<Taxpayer> list) {
        return list.stream().sorted(Comparator.comparing(Taxpayer::getId)).toList();
    }

    private Taxpayer getById(Long id) {
        return taxpayerRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Налогоплательщик с ID " + id + " не найден"));
    }
}
