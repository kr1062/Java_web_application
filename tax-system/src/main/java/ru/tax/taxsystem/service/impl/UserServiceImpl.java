package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.user.UserRequest;
import ru.tax.taxsystem.dto.user.UserResponse;
import ru.tax.taxsystem.dto.user.UserResponseList;
import ru.tax.taxsystem.exception.EmailAlreadyExistsException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.UserMapper;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.repository.UserRepository;
import ru.tax.taxsystem.service.UserService;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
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
                .orElseThrow(() -> new EntityNotFoundException("User with email " + email + " not found"));
    }

    @Transactional(readOnly = true)
    @Override
    public UserResponseList findAll() {
        return userMapper.toListResponse(userRepository.findAll());
    }

    @Transactional(readOnly = true)
    @Override
    public UserResponse findById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        return userMapper.toResponse(user);
    }

    @Transactional
    @Override
    public UserResponse save(UserRequest userRequest) {
        if (userRepository.existsByEmail(userRequest.getEmail())) {
            throw new EmailAlreadyExistsException("Email " + userRequest.getEmail() + " already exists");
        }
        User user = new User();
        user.setEmail(userRequest.getEmail());
        user.setPassword(passwordEncoder.encode(userRequest.getPassword()));
        user.setFullName(userRequest.getFullName());
        user.setRole(userRequest.getRole());

        User savedUser = userRepository.save(user);

        if (userRequest.getRole() == Role.TAXPAYER) {
            Taxpayer taxpayer = new Taxpayer();
            taxpayer.setInn(generateTempInn());
            taxpayer.setName(userRequest.getFullName());
            taxpayer.setTaxpayerType("INDIVIDUAL");
            taxpayer.setRegistrationDate(LocalDate.now());
            taxpayer.setUser(savedUser);
            taxpayer.setCreatedAt(LocalDateTime.now());
            taxpayer.setUpdatedAt(LocalDateTime.now());
            taxpayerRepository.save(taxpayer);
        }

        return userMapper.toResponse(savedUser);
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        userRepository.deleteById(id);
        userRepository.flush();
    }

    private String generateTempInn() {
        long randomPart = (long) (Math.random() * 1_000_000_000L);
        return String.format("000%09d", randomPart);
    }
}