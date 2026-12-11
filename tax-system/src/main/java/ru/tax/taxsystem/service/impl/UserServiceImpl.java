package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.user.UserRequest;
import ru.tax.taxsystem.dto.user.UserResponse;
import ru.tax.taxsystem.dto.user.UserResponseList;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EmailAlreadyExistsException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.UserMapper;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.repository.UserRepository;
import ru.tax.taxsystem.service.UserService;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final TaxpayerRepository taxpayerRepository;

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }

    @Override
    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("Пользователь " + email + " не найден"));
    }

    @Transactional(readOnly = true)
    @Override
    public UserResponseList findAll() {
        return userMapper.toListResponse(userRepository.findAll().stream()
                .sorted(Comparator.comparing(User::getId)).toList());
    }

    @Transactional(readOnly = true)
    @Override
    public UserResponse findById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Пользователь с ID " + id + " не найден"));
        return userMapper.toResponse(user);
    }

    /**
     * Создаёт пользователя. Для роли TAXPAYER сразу создаётся привязанная карточка налогоплательщика
     * (физическое лицо) с временным ИНН, который инспектор затем заменяет настоящим.
     */
    @Transactional
    @Override
    public UserResponse save(UserRequest userRequest) {
        String email = userRequest.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException("Пользователь с email " + email + " уже существует");
        }
        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(userRequest.getPassword()));
        user.setFullName(userRequest.getFullName().trim());
        user.setRole(userRequest.getRole());

        User savedUser = userRepository.save(user);

        if (userRequest.getRole() == Role.TAXPAYER) {
            Taxpayer taxpayer = new Taxpayer();
            taxpayer.setInn(generateTempInn());
            taxpayer.setName(user.getFullName());
            taxpayer.setTaxpayerType("INDIVIDUAL");
            taxpayer.setRegistrationDate(LocalDate.now());
            taxpayer.setUser(savedUser);
            taxpayer.setCreatedAt(LocalDateTime.now());
            taxpayer.setUpdatedAt(LocalDateTime.now());
            taxpayerRepository.save(taxpayer);
        }

        log.info("Создан пользователь id={} с ролью {}", savedUser.getId(), savedUser.getRole());
        return userMapper.toResponse(savedUser);
    }

    @Override
    @Transactional
    public void deleteById(Long id, String currentEmail) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Пользователь с ID " + id + " не найден"));
        if (user.getEmail().equalsIgnoreCase(currentEmail)) {
            throw new BusinessException("Нельзя удалить собственную учётную запись");
        }
        taxpayerRepository.findByUserEmail(user.getEmail()).ifPresent(t -> t.setUser(null));
        userRepository.delete(user);
        userRepository.flush();
        log.info("Удалён пользователь id={} администратором {}", id, currentEmail);
    }

    private String generateTempInn() {
        String inn;
        do {
            inn = String.format("000%09d", RANDOM.nextInt(1_000_000_000));
        } while (taxpayerRepository.existsByInn(inn));
        return inn;
    }
}
