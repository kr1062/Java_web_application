package ru.tax.taxsystem.mapper;

import ru.tax.taxsystem.dto.user.UserResponse;
import ru.tax.taxsystem.dto.user.UserResponseList;
import ru.tax.taxsystem.model.User;
import java.util.List;

public interface UserMapper {
    UserResponse toResponse(User user);
    List<UserResponse> toResponseList(List<User> users);
    UserResponseList toListResponse(List<User> users);
}