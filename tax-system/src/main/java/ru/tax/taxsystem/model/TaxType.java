package ru.tax.taxsystem.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "tax_types")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxType {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false)
    private String category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;
}