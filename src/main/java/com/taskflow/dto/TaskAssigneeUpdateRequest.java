package com.taskflow.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * TaskAssigneeUpdateRequest — cuerpo del PATCH /tasks/{id}/assignee.
 * Solo permite actualizar el identificador del responsable.
 */
public record TaskAssigneeUpdateRequest(

        @NotNull(message = "El responsable es obligatorio.")
        @Positive(message = "El identificador del responsable debe ser positivo.")
        Long assigneeId
) {
}
