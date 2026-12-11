package ru.tax.taxsystem.mapper;

import org.springframework.stereotype.Component;
import ru.tax.taxsystem.dto.user.UserResponse;
import ru.tax.taxsystem.dto.user.UserResponseList;
import ru.tax.taxsystem.model.User;
import java.util.List;

@Component
public class UserMapperImpl implements UserMapper {
    @Override
    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getIsActive()
        );
    }
    @Override
    public List<UserResponse> toResponseList(List<User> users) {
        return users.stream().map(this::toResponse).toList();
    }
    @Override
    public UserResponseList toListResponse(List<User> users) {
        List<UserResponse> responses = toResponseList(users);
        return new UserResponseList(responses, responses.size());
    }
}