package kz.worktrack.auth;

import java.util.Set;

import jakarta.validation.constraints.NotNull;

/** Full list of workplaces of the employee; an empty list removes all of them. */
record WorkplaceAssignmentRequest(@NotNull Set<@NotNull Long> workplaceIds) {
}
