package com.tripmate.groups;
import jakarta.validation.constraints.NotBlank;
public final class DeliberationRequests { private DeliberationRequests(){} public record Create(@NotBlank String topic){} public record State(@NotBlank String status){} }
