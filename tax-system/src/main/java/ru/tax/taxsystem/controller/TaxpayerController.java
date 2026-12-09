package ru.tax.taxsystem.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.*;
import ru.tax.taxsystem.service.TaxpayerService;
import java.util.List;

@RestController
@RequestMapping("/api/v1/taxpayers")
@RequiredArgsConstructor
public class TaxpayerController {
    private final TaxpayerService taxpayerService;

    @GetMapping
    public ResponseEntity<TaxpayerResponseList> getAll() {
        return ResponseEntity.ok(taxpayerService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TaxpayerFullResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(taxpayerService.findById(id));
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody TaxpayerRequest request) {
        return ResponseEntity.ok(taxpayerService.save(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody TaxpayerRequest request) {
        return ResponseEntity.ok(taxpayerService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        taxpayerService.deleteById(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/search/name")
    public ResponseEntity<TaxpayerResponseList> searchByName(@RequestParam String name) {
        return ResponseEntity.ok(taxpayerService.findByName(name));
    }

    @GetMapping("/search/type")
    public ResponseEntity<TaxpayerResponseList> filterByType(@RequestParam String type) {
        return ResponseEntity.ok(taxpayerService.findByType(type));
    }
}