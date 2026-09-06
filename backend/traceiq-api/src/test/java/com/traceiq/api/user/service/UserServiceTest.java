package com.traceiq.api.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.traceiq.api.common.exception.EmailAlreadyExistsException;
import com.traceiq.api.common.exception.InvalidCredentialsException;
import com.traceiq.api.security.JwtService;
import com.traceiq.api.user.dto.UserLoginRequest;
import com.traceiq.api.user.dto.UserRegistrationRequest;
import com.traceiq.api.user.dto.UserUpdateRequest;
import com.traceiq.api.user.entity.Role;
import com.traceiq.api.user.entity.User;
import com.traceiq.api.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private UserService userService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldHashPasswordWhenRegisteringUser() {

        UserRegistrationRequest request =
                new UserRegistrationRequest();

        request.setName("Test User");
        request.setEmail("test@example.com");
        request.setPassword("MyPassword123");

        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode("MyPassword123"))
                .thenReturn("hashed-password");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        var response = userService.registerUser(request);

        assertThat(response).isNotNull();

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository)
                .save(userCaptor.capture());

        User savedUser = userCaptor.getValue();

        assertThat(savedUser.getPassword())
                .isEqualTo("hashed-password");

        assertThat(savedUser.getPassword())
                .isNotEqualTo("MyPassword123");
    }

    @Test
    void shouldRejectDuplicateEmail() {

        UserRegistrationRequest request =
                new UserRegistrationRequest();

        request.setName("Another User");
        request.setEmail("alice@gmail.com");
        request.setPassword("Password123");

        User existingUser = new User();

        when(userRepository.findByEmail("alice@gmail.com"))
                .thenReturn(Optional.of(existingUser));

        assertThatThrownBy(() ->
                userService.registerUser(request)
        )
        .isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void shouldLoginSuccessfully() {

        User user = new User();

        user.setName("Alice");
        user.setEmail("alice@gmail.com");
        user.setPassword("hashed-password");
        user.setRole(Role.USER);

        UserLoginRequest request =
                new UserLoginRequest();

        request.setEmail("alice@gmail.com");
        request.setPassword("AlicePassword123");

        when(userRepository.findByEmail("alice@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "AlicePassword123",
                "hashed-password"))
                .thenReturn(true);

        when(jwtService.generateToken(
                "alice@gmail.com",
                Role.USER))
                .thenReturn("fake-jwt-token");

        var response = userService.login(request);

        assertThat(response).isNotNull();

        assertThat(response.getToken())
                .isEqualTo("fake-jwt-token");

        verify(passwordEncoder)
                .matches(
                        "AlicePassword123",
                        "hashed-password");

        verify(jwtService)
                .generateToken(
                        "alice@gmail.com",
                        Role.USER);
    }

    @Test
    void shouldRejectWrongPassword() {

        User user = new User();

        user.setName("Alice");
        user.setEmail("alice@gmail.com");
        user.setPassword("hashed-password");
        user.setRole(Role.USER);

        UserLoginRequest request =
                new UserLoginRequest();

        request.setEmail("alice@gmail.com");
        request.setPassword("WrongPassword123");

        when(userRepository.findByEmail("alice@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "WrongPassword123",
                "hashed-password"))
                .thenReturn(false);

        assertThatThrownBy(() ->
                userService.login(request)
        )
        .isInstanceOf(InvalidCredentialsException.class);

        verify(passwordEncoder)
                .matches(
                        "WrongPassword123",
                        "hashed-password");
    }

    @Test
    void userShouldBeAbleToUpdateOwnUser() {

        User user = new User(
                "Alice",
                "alice@gmail.com",
                "old-password"
        );

        user.setRole(Role.USER);

        UserUpdateRequest request =
                new UserUpdateRequest();

        request.setName("Alice Updated");

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "alice@gmail.com",
                        null,
                        List.of(
                                new SimpleGrantedAuthority("ROLE_USER")
                        )
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        when(userRepository.findById(12L))
                .thenReturn(Optional.of(user));

        when(userRepository.save(user))
                .thenReturn(user);

        var result =
                userService.updateUser(12L, request);

        assertThat(result).isNotNull();

        assertThat(result.getName())
                .isEqualTo("Alice Updated");
    }

    @Test
    void userShouldNotBeAbleToUpdateAnotherUser() {

        User user = new User(
                "Bob",
                "bob@gmail.com",
                "old-password"
        );

        user.setRole(Role.USER);

        UserUpdateRequest request =
                new UserUpdateRequest();

        request.setName("Bob Updated");

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "alice@gmail.com",
                        null,
                        List.of(
                                new SimpleGrantedAuthority("ROLE_USER")
                        )
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        when(userRepository.findById(12L))
                .thenReturn(Optional.of(user));

        assertThatThrownBy(() ->
                userService.updateUser(12L, request)
        )
        .isInstanceOf(AccessDeniedException.class);
    }
}