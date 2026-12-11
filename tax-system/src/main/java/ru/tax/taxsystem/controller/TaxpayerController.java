package ru.tax.taxsystem.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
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
    public ResponseEntity<TaxpayerResponseList> getAll(Authentication authentication) {
        boolean isTaxpayer = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TAXPAYER"));

        if (isTaxpayer) {
            return ResponseEntity.ok(taxpayerService.findMyTaxpayer(authentication.getName()));
        }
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

    @GetMapping("/search")
    public ResponseEntity<TaxpayerResponseList> search(@RequestParam String query, Authentication authentication) {
        boolean isTaxpayer = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TAXPAYER"));

        if (isTaxpayer) {
            return ResponseEntity.ok(taxpayerService.findMyTaxpayer(authentication.getName()));
        }
        return ResponseEntity.ok(taxpayerService.search(query));
    }

    @GetMapping("/search/type")
    public ResponseEntity<TaxpayerResponseList> filterByType(@RequestParam String type, Authentication authentication) {
        boolean isTaxpayer = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TAXPAYER"));

        if (isTaxpayer) {
            return ResponseEntity.ok(taxpayerService.findMyTaxpayer(authentication.getName()));
        }
        return ResponseEntity.ok(taxpayerService.findByType(type));
    }
}