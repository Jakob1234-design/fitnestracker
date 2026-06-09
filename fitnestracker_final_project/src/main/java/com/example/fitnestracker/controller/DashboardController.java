package com.example.fitnestracker.controller;

import com.example.fitnestracker.entity.User;
import com.example.fitnestracker.entity.Workout;
import com.example.fitnestracker.service.ExerciseService;
import com.example.fitnestracker.service.UserService;
import com.example.fitnestracker.service.WorkoutService;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import java.time.LocalDate;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Controller
public class DashboardController {

    private static final Path PROFILE_UPLOAD_DIR = Paths.get("uploads", "profile-pictures");

    private final UserService userService;
    private final WorkoutService workoutService;
    private final ExerciseService exerciseService;

    public DashboardController(UserService userService, WorkoutService workoutService, ExerciseService exerciseService) {
        this.userService = userService;
        this.workoutService = workoutService;
        this.exerciseService = exerciseService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        String username = authentication != null ? authentication.getName() : null;

        model.addAttribute("username", username != null ? username : "Unbekannt");
        model.addAttribute("todayExercises", 0);
        model.addAttribute("todaySets", 0);
        model.addAttribute("workoutsThisWeek", 0);
        model.addAttribute("dashboardError", null);

        try {
            if (username == null) {
                throw new IllegalArgumentException("Keine Authentifizierung gefunden.");
            }

            User user = userService.findByUsername(username);
            Workout todayWorkout = workoutService.getOrCreateTodayWorkout(user);
            WorkoutService.DashboardStats stats = workoutService.buildDashboardStats(user);

            model.addAttribute("todayWorkout", todayWorkout);
            model.addAttribute("todayExercises", stats.getTodayExercises());
            model.addAttribute("todaySets", stats.getTodaySets());
            model.addAttribute("workoutsThisWeek", stats.getWorkoutsThisWeek());
            model.addAttribute("profileUsername", user.getUsername());
            model.addAttribute("today", LocalDate.now());
            model.addAttribute("profileEmail", user.getEmail());
            model.addAttribute("profilePictureUrl", user.getProfilePictureUrl());
        } catch (Exception e) {
            model.addAttribute("dashboardError", e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        return "dashboard";
    }

    @GetMapping("/api/chart/volume")
    @ResponseBody
    public Map<String, Object> getVolumeChart(Authentication auth) {
        User user = userService.findByUsername(auth.getName());
        Map<String, Double> data = workoutService.getVolumePerDay(user);
        return Map.of(
                "labels", data.keySet(),
                "data", data.values());
    }

    @GetMapping("/api/chart/exercises")
    @ResponseBody
    public List<Map<String, Object>> getAvailableExercises(Authentication auth) {
        User user = userService.findByUsername(auth.getName());
        return exerciseService.getAvailableExercises(user).stream()
                .map(exercise -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("id", exercise.getId());
                    map.put("name", exercise.getName());
                    return map;
                })
                .toList();
    }

    @GetMapping("/api/chart/exercise-max")
    @ResponseBody
    public Map<String, Object> getExerciseMaxChart(Authentication auth, @RequestParam Long exerciseId) {
        User user = userService.findByUsername(auth.getName());
        Map<String, Double> data = workoutService.getMaxWeightPerDay(user, exerciseId);
        return Map.of(
                "labels", data.keySet(),
                "data", data.values());
    }

    @PostMapping("/profile")
    public String updateProfile(Authentication auth,
                                @RequestParam String username,
                                @RequestParam String email,
                                @RequestParam(required = false) String profilePictureUrl,
                                @RequestParam(name = "profilePictureFile", required = false) MultipartFile profilePictureFile,
                                @RequestParam(name = "newPassword", required = false) String newPassword,
                                RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(auth.getName());
        try {
            String finalProfilePictureUrl = profilePictureUrl;
            if (profilePictureFile != null && !profilePictureFile.isEmpty()) {
                finalProfilePictureUrl = storeProfileImage(profilePictureFile);
            }
            userService.updateProfile(user, username, email, finalProfilePictureUrl, newPassword);
            redirectAttributes.addFlashAttribute("profileSuccess", "Profil erfolgreich aktualisiert.");
            if (!auth.getName().equals(username.trim())) {
                SecurityContextHolder.clearContext();
                return "redirect:/login?profileUpdated";
            }
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("profileError", e.getMessage());
        }
        return "redirect:/dashboard";
    }

    @GetMapping("/profile/image/{filename:.+}")
    public ResponseEntity<Resource> serveProfileImage(@PathVariable String filename) {
        try {
            Path file = PROFILE_UPLOAD_DIR.resolve(filename).normalize();
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new IllegalArgumentException("Profilbild nicht gefunden.");
            }
            String contentType = Files.probeContentType(file);
            return ResponseEntity.ok()
                    .contentType(contentType != null ? MediaType.parseMediaType(contentType) : MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                    .body(resource);
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Profilbild kann nicht geladen werden.", e);
        } catch (IOException e) {
            throw new IllegalArgumentException("Profilbild kann nicht geladen werden.", e);
        }
    }

    private String storeProfileImage(MultipartFile file) {
        try {
            Files.createDirectories(PROFILE_UPLOAD_DIR);
            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf('.'));
            }
            String filename = UUID.randomUUID() + extension;
            Path target = PROFILE_UPLOAD_DIR.resolve(filename);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return "/profile/image/" + filename;
        } catch (IOException e) {
            throw new IllegalArgumentException("Profilbild konnte nicht gespeichert werden.", e);
        }
    }

}
