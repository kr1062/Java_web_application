package ru.tax.taxsystem.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "taxpayers")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Taxpayer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String inn;

    private String kpp;
    private String ogrn;

    @Column(nullable = false)
    private String name;

    @Column(name = "taxpayer_type", nullable = false)
    private String taxpayerType;

    @Column(columnDefinition = "TEXT")
    private String address;

    private String phone;
    private String email;

    @Column(name = "registration_date", nullable = false)
    private LocalDate registrationDate;

    @Column(name = "tax_inspectorate_code")
    private String taxInspectorateCode;

    // СВЯЗЬ: ссылка на пользователя (может быть null, если налогоплательщик без аккаунта)
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at")
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "taxpayer", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<TaxAccrual> accruals = new ArrayList<>();

    @OneToMany(mappedBy = "taxpayer", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<TaxDeclaration> declarations = new ArrayList<>();

    @OneToMany(mappedBy = "taxpayer", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Payment> payments = new ArrayList<>();
}