package org.kajip.app.greeting.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Kept apart from the Greeting domain record so the API input and the domain can change alone.
record GreetingRequest(@NotBlank @Size(min = 1, max = 200) String message) {}
