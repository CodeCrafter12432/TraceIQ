package com.traceiq.api.user.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.traceiq.api.user.entity.User;

public interface UserRepository extends JpaRepository<User,Long>{
 
       Optional<User> findByEmail(String email);
       List<User> findByNameContainingIgnoreCase(String name);

}
