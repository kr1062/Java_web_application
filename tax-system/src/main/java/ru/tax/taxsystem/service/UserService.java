package ru.tax.taxsystem.service;

import ru.tax.taxsystem.dto.user.UserRequest;
import ru.tax.taxsystem.dto.user.UserResponse;
import ru.tax.taxsystem.dto.user.UserResponseList;
import ru.tax.taxsystem.model.User;

public interface UserService {
    boolean existsByEmail(String email);
    User findByEmail(String email);
    UserResponseList findAll();
    UserResponse findById(Long id);
    UserResponse save(UserRequest userRequest);
    /** Удаляет пользователя; currentEmail — администратор, выполняющий операцию (себя удалить нельзя). */
    void deleteById(Long id, String currentEmail);
}
