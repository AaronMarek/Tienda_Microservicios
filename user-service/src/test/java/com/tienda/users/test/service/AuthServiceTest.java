package com.tienda.users.test.service;

import com.tienda.users.dto.AuthRequest;
import com.tienda.users.dto.AuthResponse;
import com.tienda.users.dto.UserRequest;
import com.tienda.users.dto.UserResponse;
import com.tienda.users.entity.User;
import com.tienda.users.exception.InvalidCredentialsException;
import com.tienda.users.repository.UserRepository;
import com.tienda.users.security.JwtUtil;
import com.tienda.users.service.AuthService;
import com.tienda.users.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private UserService userService;

    @InjectMocks
    private AuthService authService;

    @Test
    void login_withValidCredentials_returnsToken() {
        when(userRepository.findByEmail("aaron@test.com")).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);
        when(jwtUtil.generarToken("aaron@test.com", "USER")).thenReturn("token-falso");

        AuthResponse response = authService.login(credentials("aaron@test.com", "123456"));

        assertThat(response.getToken()).isEqualTo("token-falso");
        assertThat(response.getRol()).isEqualTo("USER");
    }

    @Test
    void login_withWrongPassword_throwsInvalidCredentials() {
        when(userRepository.findByEmail("aaron@test.com")).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("mala", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(credentials("aaron@test.com", "mala")))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(jwtUtil, never()).generarToken(any(), any());
    }

    @Test
    void login_withUnknownEmail_throwsSameError() {
        when(userRepository.findByEmail("nadie@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(credentials("nadie@test.com", "123456")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Credenciales incorrectas");

        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    void register_returnsTokenForCreatedUser() {
        UserResponse created = new UserResponse();
        created.setEmail("nuevo@test.com");
        created.setRol("USER");
        when(userService.create(any(UserRequest.class))).thenReturn(created);
        when(jwtUtil.generarToken("nuevo@test.com", "USER")).thenReturn("token-nuevo");

        AuthResponse response = authService.register(new UserRequest());

        assertThat(response.getToken()).isEqualTo("token-nuevo");
        assertThat(response.getEmail()).isEqualTo("nuevo@test.com");
    }

    private AuthRequest credentials(String email, String password) {
        AuthRequest dto = new AuthRequest();
        dto.setEmail(email);
        dto.setPassword(password);
        return dto;
    }

    private User user() {
        User user = new User();
        user.setEmail("aaron@test.com");
        user.setPassword("hash");
        user.setRol(User.Rol.USER);
        return user;
    }
}