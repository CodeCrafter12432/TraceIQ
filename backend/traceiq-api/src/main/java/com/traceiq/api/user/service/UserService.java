package com.traceiq.api.user.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import com.traceiq.api.common.exception.EmailAlreadyExistsException;
import com.traceiq.api.common.exception.InvalidCredentialsException;
import com.traceiq.api.common.exception.UserNotFoundException;
import com.traceiq.api.security.JwtService;
import com.traceiq.api.user.dto.UserRegistrationRequest;
import com.traceiq.api.user.dto.UserResponse;
import com.traceiq.api.user.entity.Role;
import com.traceiq.api.user.entity.User;
import com.traceiq.api.user.repository.UserRepository;
import com.traceiq.api.user.dto.LoginResponse;
import com.traceiq.api.user.dto.UserLoginRequest;


@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService) {

    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.jwtService = jwtService;
}

    // CREATE
    public UserResponse registerUser(UserRegistrationRequest request) {

        Optional<User> existingUser =
                userRepository.findByEmail(request.getEmail());

        if (existingUser.isPresent()) {
            throw new EmailAlreadyExistsException("Email already exists");
        }

        User user = new User();

        user.setName(request.getName());
        user.setEmail(request.getEmail());

        String hashedPassword =
                passwordEncoder.encode(request.getPassword());

        user.setPassword(hashedPassword);

        user.setRole(Role.USER);

        User savedUser = userRepository.save(user);

        return new UserResponse(
                savedUser.getId(),
                savedUser.getName(),
                savedUser.getEmail()
        );
    }

  public LoginResponse login(UserLoginRequest request) {

    User user = userRepository.findByEmail(request.getEmail())
            .orElseThrow(() ->
                    new InvalidCredentialsException(
                            "Invalid email or password"));

    boolean passwordMatches = passwordEncoder.matches(
            request.getPassword(),
            user.getPassword()
    );

    if (!passwordMatches) {
        throw new InvalidCredentialsException(
                "Invalid email or password");
    }

    String token = jwtService.generateToken(
        user.getEmail(),
        user.getRole()
);

    return new LoginResponse(token);
}
    // READ ALL
    public Page<UserResponse> getAllUsers(Pageable pageable) {

        return userRepository.findAll(pageable)
                .map(user -> new UserResponse(
                        user.getId(),
                        user.getName(),
                        user.getEmail()
                ));
    }

    // READ BY ID
    public UserResponse getUserById(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found"));

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail()
        );
    }

    // UPDATE
    public UserResponse updateUser(
        Long id,
        UserRegistrationRequest request) {

    User user = userRepository.findById(id)
            .orElseThrow(() ->
                    new UserNotFoundException("User not found"));

    Authentication authentication =
            SecurityContextHolder.getContext()
                    .getAuthentication();

    String currentUserEmail = authentication.getName();

    boolean isAdmin = authentication.getAuthorities()
            .stream()
            .anyMatch(authority ->
                    authority.getAuthority()
                            .equals("ROLE_ADMIN"));

    boolean isOwner =
            user.getEmail().equals(currentUserEmail);

    if (!isAdmin && !isOwner) {
        throw new AccessDeniedException(
                "You are not allowed to update this user");
    }

    Optional<User> existingUser =
            userRepository.findByEmail(request.getEmail());

    if (existingUser.isPresent()
            && !existingUser.get().getId().equals(id)) {

        throw new EmailAlreadyExistsException(
                "Email already exists");
    }

    user.setName(request.getName());
    user.setEmail(request.getEmail());

    String hashedPassword =
            passwordEncoder.encode(request.getPassword());

    user.setPassword(hashedPassword);

    User updatedUser = userRepository.save(user);

    return new UserResponse(
            updatedUser.getId(),
            updatedUser.getName(),
            updatedUser.getEmail()
    );
}
    // DELETE
    public void deleteUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found"));

        userRepository.delete(user);
    }

    // SEARCH
    public List<UserResponse> searchUsers(String name) {

        return userRepository
                .findByNameContainingIgnoreCase(name)
                .stream()
                .map(user -> new UserResponse(
                        user.getId(),
                        user.getName(),
                        user.getEmail()
                ))
                .toList();
    }
}