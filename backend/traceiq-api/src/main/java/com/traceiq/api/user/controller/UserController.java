package com.traceiq.api.user.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.traceiq.api.user.dto.UserRegistrationRequest;
import com.traceiq.api.user.dto.UserResponse;
import com.traceiq.api.user.dto.UserUpdateRequest;
import com.traceiq.api.user.service.UserService;

import jakarta.validation.Valid;

import com.traceiq.api.user.dto.LoginResponse;
import com.traceiq.api.user.dto.UserLoginRequest;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
     private final UserService userService;

     public UserController(UserService userService){
        this.userService = userService;
     }
     @PostMapping("/register")
    public ResponseEntity<UserResponse> registerUser(
        @Valid @RequestBody UserRegistrationRequest request){
        UserResponse response = userService.registerUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
     }
@GetMapping
public ResponseEntity<Page<UserResponse>> getAllUsers(Pageable pageable) {

    return ResponseEntity.ok(
            userService.getAllUsers(pageable)
    );
}
@GetMapping("/{id}")
public ResponseEntity<UserResponse> getUserById(
        @PathVariable Long id){

    return ResponseEntity.ok(
            userService.getUserById(id)
    );
}
@PutMapping("/{id}")
public ResponseEntity<UserResponse> updateUser(
        @PathVariable Long id,
        @Valid @RequestBody UserUpdateRequest request) {

    return ResponseEntity.ok(
        userService.updateUser(id, request)
    );
}
@DeleteMapping("/{id}")
public ResponseEntity<Void> deleteUser(
        @PathVariable Long id){

    userService.deleteUser(id);

    return ResponseEntity.noContent().build();
}
@GetMapping("/search")
public ResponseEntity<List<UserResponse>> searchUsers(
        @RequestParam String name) {

    return ResponseEntity.ok(
            userService.searchUsers(name)
    );
}
@PostMapping("/login")
public ResponseEntity<LoginResponse> login(
        @Valid @RequestBody UserLoginRequest request) {

    return ResponseEntity.ok(
            userService.login(request)
    );
}
}
