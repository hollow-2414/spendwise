
package com.spendwise.identity.service;

import com.spendwise.identity.dto.request.RegisterRequest;
import com.spendwise.identity.dto.response.UserResponse;
import com.spendwise.identity.entity.User;
import com.spendwise.identity.exception.UserAlreadyExistsException;
import com.spendwise.identity.mapper.UserMapper;
import com.spendwise.identity.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserService userService;

    private RegisterRequest request;

    @BeforeEach
    void setUp() {
        request = new RegisterRequest(
                "Aman Kumar",
                "AMan@example.com",
                "StrongPassword123"
        );
    }

    @Test
    void registerShouldCreateUserSuccessfully() {

        when(userRepository.existsByEmail("aman@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPassword123"))
                .thenReturn("encoded-password");

        User savedUser = new User();

        savedUser.setId(UUID.randomUUID());
        savedUser.setFullName("Aman Kumar");
        savedUser.setEmail("aman@example.com");
        savedUser.setPasswordHash("encoded-password");
        savedUser.setCreatedAt(Instant.now());

        when(userRepository.save(any(User.class)))
                .thenReturn(savedUser);

        UserResponse expectedResponse = new UserResponse(
                savedUser.getId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedUser.getCreatedAt()
        );

        when(userMapper.toResponse(savedUser))
                .thenReturn(expectedResponse);

        UserResponse response = userService.register(request);

        assertNotNull(response);
        assertEquals("aman@example.com", response.email());
        assertEquals("Aman Kumar", response.fullName());

        verify(userRepository).save(any(User.class));
        verify(passwordEncoder).encode("StrongPassword123");
    }

    @Test
    void registerShouldRejectDuplicateEmail() {

        when(userRepository.existsByEmail("aman@example.com"))
                .thenReturn(true);

        assertThrows(
                UserAlreadyExistsException.class,
                () -> userService.register(request)
        );

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void registerShouldRejectPasswordLongerThan72Bytes() {

        String longPassword = "a".repeat(73);

        RegisterRequest invalidRequest = new RegisterRequest(
                "Aman Kumar",
                "aman@example.com",
                longPassword
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> userService.register(invalidRequest)
        );

        verify(userRepository, never()).save(any(User.class));
    }
}

