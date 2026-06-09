package com.example.fitnestracker.service;

import com.example.fitnestracker.dto.RegisterForm;
import com.example.fitnestracker.entity.User;
import com.example.fitnestracker.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User registerUser(RegisterForm form) {
        if (userRepository.existsByUsername(form.getUsername())) {
            throw new IllegalArgumentException("Der Benutzername ist bereits vergeben.");
        }
        if (userRepository.existsByEmail(form.getEmail())) {
            throw new IllegalArgumentException("Die E-Mail ist bereits registriert.");
        }

        User user = new User();
        user.setUsername(form.getUsername().trim());
        user.setEmail(form.getEmail().trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(form.getPassword()));
        return userRepository.save(user);
    }

    public User findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Benutzer wurde nicht gefunden."));
    }

    public User updateProfile(User user,
                              String newUsername,
                              String newEmail,
                              String profilePictureUrl,
                              String newPassword) {
        String normalizedUsername = newUsername.trim();
        String normalizedEmail = newEmail.trim().toLowerCase();

        if (!user.getUsername().equals(normalizedUsername) && userRepository.existsByUsername(normalizedUsername)) {
            throw new IllegalArgumentException("Der Benutzername ist bereits vergeben.");
        }
        if (!user.getEmail().equals(normalizedEmail) && userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("Die E-Mail ist bereits registriert.");
        }

        user.setUsername(normalizedUsername);
        user.setEmail(normalizedEmail);
        user.setProfilePictureUrl(profilePictureUrl == null || profilePictureUrl.isBlank() ? null : profilePictureUrl.trim());

        if (newPassword != null && !newPassword.isBlank()) {
            user.setPassword(passwordEncoder.encode(newPassword));
        }

        return userRepository.save(user);
    }
}
