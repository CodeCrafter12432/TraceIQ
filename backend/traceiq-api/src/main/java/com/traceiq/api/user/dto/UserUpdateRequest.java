package com.traceiq.api.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public class UserUpdateRequest {

    @Size(min = 3, max = 50,
          message = "Name must be between 3 and 50 characters")
    private String name;

    @Email(message = "Invalid email format")
    private String email;

    @Size(min = 8, max = 100,
          message = "Password must be between 8 and 100 characters")
    private String password;

    public UserUpdateRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}