# Copilot CLI Session

> [!NOTE]
> - **Session ID:** `397c100b-96bc-40bd-8ca0-999935ecd1ad`  
> - **Started:** 12/7/2026, 12:16:17 PM  
> - **Duration:** 43s  
> - **Exported:** 12/7/2026, 12:17:00 PM  

---

<sub>2s</sub>

### Warning

MCP servers: 1 still pending (taskflow). Open /mcp for details.

---

<sub>2s</sub>

### User

Revisa semana3/proyecto-final.diff contra la especificación specs/assignee.md.

---

<sub>6s</sub>

### `skill`

**code-refactor-review**

<details>
<summary>Arguments</summary>

```json
{
  "skill": "code-refactor-review"
}
```

</details>

```
Skill "code-refactor-review" loaded successfully. Follow the instructions in the skill context.

[cost: 0% used · $0.30 left]
```


---

<sub>7s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/semana3/proyecto-final.diff.**

`/home/bruno/academia/taskflow-copilot-brunoanc/semana3/proyecto-final.diff`

<details>
<summary>248 lines</summary>

```diff
diff --git a/src/main/java/com/taskflow/controller/TaskController.java b/src/main/java/com/taskflow/controller/TaskController.java
index 5c41d2f..945d4b8 100644
--- a/src/main/java/com/taskflow/controller/TaskController.java
+++ b/src/main/java/com/taskflow/controller/TaskController.java
@@ -1,5 +1,6 @@
 package com.taskflow.controller;
 
+import com.taskflow.dto.TaskAssigneeUpdateRequest;
 import com.taskflow.dto.TaskRequest;
 import com.taskflow.dto.TaskResponse;
 import com.taskflow.dto.TaskStatusUpdateRequest;
@@ -150,4 +151,16 @@ public class TaskController {
         Task actualizada = taskService.cambiarStatus(id, request.status());
         return TaskMapper.aResponse(actualizada);
     }
+
+    /** PATCH /tasks/{id}/assignee — cambia solo el responsable; 404 si la tarea no existe. */
+    @Operation(summary = "Cambia el responsable de una tarea",
+            description = "Actualiza solo el responsable. Una tarea terminada no se puede reasignar.")
+    @PatchMapping("/tasks/{id}/assignee")
+    public TaskResponse patchAssignee(@PathVariable("id") Long id,
+                                      @Valid @RequestBody TaskAssigneeUpdateRequest request) {
+        Task tarea = taskService.buscarPorId(id)
+                .orElseThrow(() -> new TaskNotFoundException(id));
+        Task actualizada = taskService.reasignar(tarea, request.assigneeId());
+        return TaskMapper.aResponse(actualizada);
+    }
 }
diff --git a/src/main/java/com/taskflow/dto/TaskAssigneeUpdateRequest.java b/src/main/java/com/taskflow/dto/TaskAssigneeUpdateRequest.java
new file mode 100644
index 0000000..9aad121
--- /dev/null
+++ b/src/main/java/com/taskflow/dto/TaskAssigneeUpdateRequest.java
@@ -0,0 +1,16 @@
+package com.taskflow.dto;
+
+import jakarta.validation.constraints.NotNull;
+import jakarta.validation.constraints.Positive;
+
+/**
+ * TaskAssigneeUpdateRequest — cuerpo del PATCH /tasks/{id}/assignee.
+ * Solo permite actualizar el identificador del responsable.
+ */
+public record TaskAssigneeUpdateRequest(
+
+        @NotNull(message = "El responsable es obligatorio.")
+        @Positive(message = "El identificador del responsable debe ser positivo.")
+        Long assigneeId
+) {
+}
diff --git a/src/main/java/com/taskflow/service/TaskService.java b/src/main/java/com/taskflow/service/TaskService.java
index 34b4894..9bfc57f 100644
--- a/src/main/java/com/taskflow/service/TaskService.java
+++ b/src/main/java/com/taskflow/service/TaskService.java
@@ -86,6 +86,17 @@ public class TaskService {
         return repository.save(task);
     }
 
+    /**
+     * Cambia el responsable de una tarea existente. Una tarea terminada conserva a quien la terminó.
+     */
+    public Task reasignar(Task tarea, Long assigneeId) {
+        if (tarea.getStatus() == TaskStatus.DONE) {
+            throw new TaskStateException("No se puede reasignar una tarea terminada.");
+        }
+        tarea.setAssigneeId(assigneeId);
+        return repository.save(tarea);
+    }
+
     /**
      * Completa una tarea (la pasa a DONE). DELEGA en cambiarStatus(id, DONE): un
      * solo camino para "cambiar de estado", que además hereda la traducción a 422.
diff --git a/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java b/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java
new file mode 100644
index 0000000..5caa85d
--- /dev/null
+++ b/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java
@@ -0,0 +1,108 @@
+package com.taskflow.slice;
+
+import com.taskflow.controller.TaskController;
+import com.taskflow.exception.TaskStateException;
+import com.taskflow.exception.TaskValidationException;
+import com.taskflow.model.Priority;
+import com.taskflow.model.Task;
+import com.taskflow.model.TaskStatus;
+import com.taskflow.security.JwtAuthenticationFilter;
+import com.taskflow.service.ProjectService;
+import com.taskflow.service.TaskService;
+import org.junit.jupiter.api.Test;
+import org.springframework.beans.factory.annotation.Autowired;
+import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
+import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
+import org.springframework.http.MediaType;
+import org.springframework.test.context.bean.override.mockito.MockitoBean;
+import org.springframework.test.web.servlet.MockMvc;
+
+import java.util.Optional;
+
+import static org.mockito.ArgumentMatchers.any;
+import static org.mockito.ArgumentMatchers.eq;
+import static org.mockito.Mockito.doThrow;
+import static org.mockito.Mockito.never;
+import static org.mockito.Mockito.verify;
+import static org.mockito.Mockito.when;
+import static org.hamcrest.Matchers.containsString;
+import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
+import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
+import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
+
+/** Slice web de PATCH /tasks/{id}/assignee. */
+@WebMvcTest(TaskController.class)
+@AutoConfigureMockMvc(addFilters = false)
+class ReasignarTareaControllerTest {
+
+    @Autowired
+    private MockMvc mockMvc;
+
+    @MockitoBean
+    private TaskService taskService;
+
+    @MockitoBean
+    private ProjectService projectService;
+
+    @MockitoBean
+    private JwtAuthenticationFilter jwtAuthenticationFilter;
+
+    @Test
+    void patchAssignee_tareaExistente_devuelve200ConResponsable() throws Exception {
+        Task tarea = tarea(4L, TaskStatus.TODO, 2L);
+        when(taskService.buscarPorId(4L)).thenReturn(Optional.of(tarea));
+        when(taskService.reasignar(tarea, 2L)).thenReturn(tarea);
+
+        mockMvc.perform(patch("/tasks/4/assignee")
+                        .contentType(MediaType.APPLICATION_JSON)
+                        .content("{\"assigneeId\":2}"))
+                .andExpect(status().isOk())
+                .andExpect(jsonPath("$.assigneeId").value(2));
+    }
+
+    @Test
+    void patchAssignee_tareaTerminada_devuelve422() throws Exception {
+        Task tarea = tarea(4L, TaskStatus.DONE, 3L);
+        when(taskService.buscarPorId(4L)).thenReturn(Optional.of(tarea));
+        doThrow(new TaskStateException("No se puede reasignar una tarea terminada."))
+                .when(taskService).reasignar(tarea, 2L);
+
+        mockMvc.perform(patch("/tasks/4/assignee")
+                        .contentType(MediaType.APPLICATION_JSON)
+                        .content("{\"assigneeId\":2}"))
+                .andExpect(status().isUnprocessableEntity())
+                .andExpect(jsonPath("$.message").value("No se puede reasignar una tarea terminada."));
+    }
+
+    @Test
+    void patchAssignee_tareaInexistente_devuelve404() throws Exception {
+        when(taskService.buscarPorId(99L)).thenReturn(Optional.empty());
+
+        mockMvc.perform(patch("/tasks/99/assignee")
+                        .contentType(MediaType.APPLICATION_JSON)
+                        .content("{\"assigneeId\":2}"))
+                .andExpect(status().isNotFound());
+    }
+
+    @Test
+    void patchAssignee_sinAssigneeId_devuelve400YSinReasignar() throws Exception {
+        mockMvc.perform(patch("/tasks/6/assignee")
+                        .contentType(MediaType.APPLICATION_JSON)
+                        .content("{}"))
+                .andExpect(status().isBadRequest())
+                .andExpect(jsonPath("$.errors[0]").value(containsString("assigneeId")));
+
+        mockMvc.perform(patch("/tasks/6/assignee")
+                        .contentType(MediaType.APPLICATION_JSON)
+                        .content("{\"assigneeId\":0}"))
+                .andExpect(status().isBadRequest())
+                .andExpect(jsonPath("$.errors[0]").value(containsString("assigneeId")));
+
+        verify(taskService, never()).reasignar(any(Task.class), any(Long.class));
+    }
+
+    private Task tarea(Long id, TaskStatus status, Long assigneeId) throws TaskValidationException {
+        return new Task(id, "Tarea de prueba", "Descripción", status,
+                Priority.MED, 1L, assigneeId, null);
+    }
+}
diff --git a/src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java b/src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java
new file mode 100644
index 0000000..2498b66
--- /dev/null
+++ b/src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java
@@ -0,0 +1,57 @@
+package com.taskflow.unit;
+
+import com.taskflow.exception.TaskStateException;
+import com.taskflow.exception.TaskValidationException;
+import com.taskflow.model.Priority;
+import com.taskflow.model.Task;
+import com.taskflow.model.TaskStatus;
+import com.taskflow.repository.TaskRepository;
+import com.taskflow.service.TaskService;
+import org.junit.jupiter.api.Test;
+import org.junit.jupiter.api.extension.ExtendWith;
+import org.mockito.ArgumentCaptor;
+import org.mockito.InjectMocks;
+import org.mockito.Mock;
+import org.mockito.junit.jupiter.MockitoExtension;
+
+import static org.junit.jupiter.api.Assertions.assertEquals;
+import static org.junit.jupiter.api.Assertions.assertSame;
+import static org.junit.jupiter.api.Assertions.assertThrows;
+import static org.mockito.Mockito.never;
+import static org.mockito.Mockito.verify;
+
+/** Unit de TaskService.reasignar: repositorio mockeado y entidades reales. */
+@ExtendWith(MockitoExtension.class)
+class ReasignarTareaServiceTest {
+
+    @Mock
+    private TaskRepository repository;
+
+    @InjectMocks
+    private TaskService service;
+
+    @Test
+    void reasignar_tareaPendiente_guardaElNuevoResponsable() throws TaskValidationException {
+        Task tarea = new Task(1L, "Tarea pendiente", "Descripción", TaskStatus.TODO,
+                Priority.MED, 1L, null, null);
+
+        service.reasignar(tarea, 2L);
+
+        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
+        verify(repository).save(captor.capture());
+        assertSame(tarea, captor.getValue());
+        assertEquals(2L, captor.getValue().getAssigneeId());
+    }
+
+    @Test
+    void reasignar_tareaTerminada_lanzaExcepcionYSinGuardar() throws TaskValidationException {
+        Task tarea = new Task(1L, "Tarea terminada", "Descripción", TaskStatus.DONE,
+                Priority.MED, 1L, 3L, null);
+
+        TaskStateException exception = assertThrows(TaskStateException.class,
+                () -> service.reasignar(tarea, 2L));
+
+        assertEquals("No se puede reasignar una tarea terminada.", exception.getMessage());
+        verify(repository, never()).save(tarea);
+    }
+}


[cost: 0% used · $0.30 left]
```

</details>


---

<sub>7s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md.**

`/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md`

<details>
<summary>74 lines</summary>

````
# Especificación — `PATCH /tasks/{id}/assignee`

## Qué

Un endpoint que cambia **solo** el responsable de una tarea. Hoy la única forma es `PUT /tasks/{id}`,
que obliga a mandar la tarea completa (título, prioridad, fecha…) para tocar un campo. Es el mismo
razonamiento de `PATCH /tasks/{id}/status`: un DTO chico por operación.

```
PATCH /tasks/4/assignee
Authorization: Bearer <token>
Content-Type: application/json

{ "assigneeId": 2 }
```

## Reglas

1. La tarea no existe → **`404`** con el `ErrorResponse` uniforme (`TaskNotFoundException`), resuelto
   **como en la ruta vecina** `GET /tasks/{id}`:
   `taskService.buscarPorId(id).orElseThrow(() -> new TaskNotFoundException(id))`.
2. La tarea está `DONE` → **`422`** con el `ErrorResponse` uniforme y el mensaje
   `No se puede reasignar una tarea terminada.`. Se lanza `TaskStateException`, la misma que usa
   `cambiarStatus` para su 422. Una tarea terminada conserva a quien la terminó.
3. El cuerpo no trae `assigneeId`, lo trae en `null` o trae un número menor que 1 → **`400`** por
   Bean Validation (`@NotNull` y `@Positive` en el DTO, `@Valid` en el controller). El
   `GlobalExceptionHandler` ya responde ese 400 con el detalle por campo en `errors`.
4. En cualquier otro caso: se asigna el responsable con `Task.setAssigneeId`, se guarda con el
   repositorio y responde **`200`** con el `TaskResponse` actualizado (vía `TaskMapper.aResponse`).
5. Seguridad: igual que el resto de `/tasks` (sin token → `401`). No cambies `SecurityConfig`.

**Fuera de alcance** (no lo implementes aunque parezca buena idea):

- Comprobar que el usuario `assigneeId` existe. Exigiría inyectar `UserRepository` en `TaskService`,
  y los tests existentes de `TaskService` no lo conocen.
- Quitar el responsable (`assigneeId: null`). Hoy es un 400 a propósito.

## Dónde

- DTO de entrada nuevo en `com.taskflow.dto`:
  `public record TaskAssigneeUpdateRequest(@NotNull @Positive Long assigneeId)`, con su Javadoc, en la
  misma forma que `TaskStatusUpdateRequest`.
- **Sin mapper nuevo**: la respuesta es el `TaskResponse` de siempre.
- Método nuevo en `TaskService`: `public Task reasignar(Task tarea, Long assigneeId)`. Recibe la
  tarea **ya encontrada** (el 404 lo resuelve el controller) y lanza `TaskStateException` si está
  `DONE`.
- Endpoint nuevo en `TaskController`: `@PatchMapping("/tasks/{id}/assignee")`, con
  `@PathVariable("id") Long id` y `@Valid @RequestBody TaskAssigneeUpdateRequest request`.

## Tests que deben existir al terminar

Los dos en **clases nuevas** (las que ya existen no se tocan):

- **Unit** `src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java`, con
  `@Mock TaskRepository` e `@InjectMocks TaskService`:
  - tarea `TODO` sin responsable → se llama a `save` con la tarea ya con el `assigneeId` pedido
    (compruébalo con `ArgumentCaptor`, no con lo que devuelve el mock de `save`);
  - tarea `DONE` → `TaskStateException` y `save` **nunca** se llama.
- **Slice** `src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java`, con
  `@WebMvcTest(TaskController.class)`, `@AutoConfigureMockMvc(addFilters = false)` y `@MockitoBean`
  de `TaskService`, `ProjectService` y `JwtAuthenticationFilter`:
  - `200` y `$.assigneeId` = el pedido;
  - `422` cuando `reasignar` lanza `TaskStateException`;
  - `404` cuando `buscarPorId` devuelve `Optional.empty()`;
  - `400` con el cuerpo `{}`, y `reasignar` **nunca** se llama (`verify(taskService, never())`).

## Resultado esperado con la semilla

Con la app recién arrancada con el perfil `h2` y el token de `ana`, **en este orden** (el paso 3
depende del 1):

| # | Petición | Resultado |
|---|---|---|
| 1 | `PATCH /tasks/4/assignee` con `{"assigneeId": 2}` | `200`, `assigneeId` = 2 (la tarea 4 no tenía responsable) |
| 2 | `GET /tasks/4` | `assigneeId` = 2: se guardó, no solo se respondió |
| 3 | `PATCH /tasks/4/status` con `{"status": "DONE"}` | `200`. Antes del paso 1 respondía `422` («sin responsable»): la regla de `Task.setStatus` ahora deja pasar |
| 4 | `PATCH /tasks/2/assignee` con `{"assigneeId": 3}` | `422` con `message` = `No se puede reasignar una tarea terminada.` (la 2 es `DONE`) |
| 5 | `PATCH /tasks/99/assignee` con `{"assigneeId": 2}` | `404` |
| 6 | `PATCH /tasks/6/assignee` con `{}` | `400`, y en `errors` aparece `assigneeId` |
| 7 | `PATCH /tasks/6/assignee` con `{"assigneeId": 0}` | `400` |
| 8 | el paso 1 sin token | `401` |

## Restricciones para el agente

- No modifiques, borres ni desactives ningún test existente.
- No toques archivos fuera de `TaskAssigneeUpdateRequest.java` (nuevo), `TaskService.java`,
  `TaskController.java` y las dos clases de test nuevas.
- Al terminar, `mvn -q test` tiene que pasar completo.

El pull request del proyecto final lleva además `semana3/`, `.github/skills/verificar-taskflow/casos-assignee.ps1`
y una línea nueva en `verificar.ps1`. Esos archivos los agregas tú en el proceso (PF-2 a PF-7 de la guía),
no el agente: no cuentan contra esta restricción.


[cost: 0% used · $0.30 left]
````

</details>


---

<sub>10s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/TaskController.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/TaskController.java`

<details>
<summary>153 lines</summary>

```
package com.taskflow.controller;

import com.taskflow.dto.TaskAssigneeUpdateRequest;
import com.taskflow.dto.TaskRequest;
import com.taskflow.dto.TaskResponse;
import com.taskflow.dto.TaskStatusUpdateRequest;
import com.taskflow.exception.ProjectNotFoundException;
import com.taskflow.exception.TaskNotFoundException;
import com.taskflow.exception.TaskValidationException;
import com.taskflow.mapper.TaskMapper;
import com.taskflow.model.Priority;
import com.taskflow.model.Task;
import com.taskflow.model.TaskStatus;
import com.taskflow.service.ProjectService;
import com.taskflow.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * TaskController — la PUERTA HTTP de las tareas: CRUD completo, y la entidad Task NO sale por la
 * puerta: toda firma habla en DTOs (TaskRequest / TaskResponse).
 *
 * Contrato de responsabilidades: el controller traduce HTTP <-> dominio y delega. Además de
 * TaskService, inyecta ProjectService para el cableo Task↔Project (validar que el
 * proyecto exista al crear una tarea bajo su path).
 *
 * La checked TaskValidationException se declara con throws y SUBE al GlobalExceptionHandler (que la
 * mapea a 400). No se atrapa aquí porque tiene un handler global esperándola: una excepción se
 * maneja en la capa que PUEDE hacer algo con ella, y ésa es el advice.
 */
@RestController
@Tag(name = "Tasks", description = "CRUD de tareas: crear bajo un proyecto, leer, reemplazar, cambiar estado y borrar.")
public class TaskController {

    private final TaskService taskService;
    private final ProjectService projectService;

    public TaskController(TaskService taskService, ProjectService projectService) {
        this.taskService = taskService;
        this.projectService = projectService;
    }

    /** GET /tasks — todas o filtradas por ?status= / ?priority=. Devuelve TaskResponse. */
    @Operation(summary = "Lista tareas",
            description = "Todas las tareas, o filtradas por ?status= / ?priority=. Devuelve TaskResponse.")
    @GetMapping("/tasks")
    public List<TaskResponse> getTasks(
            @RequestParam(name = "status", required = false) TaskStatus status,
            @RequestParam(name = "priority", required = false) Priority priority) {
        List<Task> tareas;
        if (status != null) {
            tareas = taskService.porEstado(status);
        } else if (priority != null) {                 // mismo patrón que ?status=
            tareas = taskService.porPrioridad(priority);
        } else {
            tareas = taskService.listar();
        }
        return tareas.stream().map(TaskMapper::aResponse).toList();
    }

    /** GET /tasks/overdue — tareas vencidas de todos los proyectos, la más vencida primero. */
    @Operation(summary = "Lista tareas vencidas",
            description = "Tareas con fecha pasada que no están DONE (Task.estaVencida()), por dueDate ascendente.")
    @GetMapping("/tasks/overdue")
    public List<TaskResponse> getOverdueTasks() {
        return taskService.vencidas().stream().map(TaskMapper::aResponse).toList();
    }

    @Operation(summary = "Lista tareas sin responsable",
            description = "Tareas de todos los proyectos sin responsable, ordenadas por fecha.")
    @GetMapping("/tasks/unassigned")
    public List<TaskResponse> getUnassignedTasks() {
        return taskService.sinResponsable().stream().map(TaskMapper::aResponse).toList();
    }

    /** GET /tasks/{id} — 200 con TaskResponse, o 404 uniforme (orElseThrow -> advice). */
    @Operation(summary = "Obtiene una tarea por id",
            description = "200 con el TaskResponse; 404 uniforme si el id no existe.")
    @GetMapping("/tasks/{id}")
    public TaskResponse getTaskPorId(@PathVariable("id") Long id) {
        Task task = taskService.buscarPorId(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
        return TaskMapper.aResponse(task);
    }

    /**
     * POST /projects/{projectId}/tasks — crea una tarea bajo un proyecto. 201 + header Location
     * apuntando a donde el recurso SE LEE (/tasks/{id}), no a la URL de creación. @Valid dispara Bean
     * Validation (400 si falla). Cableo: si el proyecto no existe -> 404 (ProjectNotFoundException).
     */
    @Operation(summary = "Crea una tarea dentro de un proyecto",
            description = "El proyecto debe existir (404 si no). La tarea nace en estado TODO.")
    @PostMapping("/projects/{projectId}/tasks")
    public ResponseEntity<TaskResponse> createTask(@PathVariable("projectId") Long projectId,
                                                   @Valid @RequestBody TaskRequest request)
            throws TaskValidationException {
        projectService.buscarPorId(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
        Task creada = taskService.crear(request, projectId);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/tasks/{id}")
                .buildAndExpand(creada.getId())
                .toUri();
        return ResponseEntity.created(location).body(TaskMapper.aResponse(creada));
    }

    /** PUT /tasks/{id} — reemplazo COMPLETO. 200 con TaskResponse; 404 si no existe. */
    @Operation(summary = "Reemplaza una tarea por completo",
            description = "Semántica PUT: conserva id, status y projectId; el resto viene del cuerpo.")
    @PutMapping("/tasks/{id}")
    public TaskResponse updateTask(@PathVariable("id") Long id,
                                   @Valid @RequestBody TaskRequest request)
            throws TaskValidationException {
        Task actualizada = taskService.reemplazar(id, request);
        return TaskMapper.aResponse(actualizada);
    }

    /** DELETE /tasks/{id} — 204 No Content; 404 uniforme si no existe (advice). */
    @Operation(summary = "Borra una tarea",
            description = "204 No Content; 404 uniforme si la tarea no existe.")
    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<Void> deleteTask(@PathVariable("id") Long id) {
        taskService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * PATCH /tasks/{id}/status — cambia SOLO el estado. 200 con TaskResponse; 404 si no existe; y
     * 422 si la regla de estado lo prohíbe (DONE sin assignee), vía TaskStateException.
     */
    @Operation(summary = "Cambia el estado de una tarea",
            description = "TODO/IN_PROGRESS/DONE. Pasar a DONE sin responsable responde 422.")
    @PatchMapping("/tasks/{id}/status")
    public TaskResponse patchStatus(@PathVariable("id") Long id,
                                    @Valid @RequestBody TaskStatusUpdateRequest request) {
        Task actualizada = taskService.cambiarStatus(id, request.status());
        return TaskMapper.aResponse(actualizada);
    }

    /** PATCH /tasks/{id}/assignee — cambia solo el responsable; 404 si la tarea no existe. */
    @Operation(summary = "Cambia el responsable de una tarea",
            description = "Actualiza solo el responsable. Una tarea terminada no se puede reasignar.")
    @PatchMapping("/tasks/{id}/assignee")
    public TaskResponse patchAssignee(@PathVariable("id") Long id,
                                      @Valid @RequestBody TaskAssigneeUpdateRequest request) {
        Task tarea = taskService.buscarPorId(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
        Task actualizada = taskService.reasignar(tarea, request.assigneeId());
        return TaskMapper.aResponse(actualizada);
    }
}


[cost: 1% used · $0.30 left]
```

</details>


---

<sub>10s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskAssigneeUpdateRequest.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskAssigneeUpdateRequest.java`

<details>
<summary>14 lines</summary>

```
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


[cost: 1% used · $0.30 left]
```

</details>


---

<sub>10s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/service/TaskService.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/service/TaskService.java`

<details>
<summary>139 lines</summary>

```
package com.taskflow.service;

import com.taskflow.dto.TaskRequest;
import com.taskflow.exception.TaskNotFoundException;
import com.taskflow.exception.TaskStateException;
import com.taskflow.exception.TaskValidationException;
import com.taskflow.mapper.TaskMapper;
import com.taskflow.model.Priority;
import com.taskflow.model.Task;
import com.taskflow.model.TaskStatus;
import com.taskflow.repository.TaskRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * TaskService — la capa de negocio de las tareas. Orquesta; las reglas viven en Task (título 3-120,
 * projectId obligatorio, dueDate no en el pasado al crear, no DONE sin assignee).
 *
 * Piezas clave:
 *   - crear(...) recibe el projectId del PATH (no un id fijo) y arma la entidad con el TaskMapper
 *     (que pasa por la factory Task.crear).
 *   - reemplazar (PUT), eliminar (DELETE) y cambiarStatus (PATCH); completar(...) DELEGA en
 *     cambiarStatus.
 *   - cambiarStatus TRADUCE la checked TaskValidationException que lanza setStatus a la unchecked
 *     TaskStateException -> el advice la mapea a 422. Sin tocar el dominio.
 *
 * La existencia del proyecto al crear (404) se valida en el controller (contra ProjectService): este
 * service no depende del repositorio de proyectos, y así el filtrado por proyecto vive solo en
 * ProjectService.tareasDe.
 */
@Service
public class TaskService {

    private final TaskRepository repository;

    public TaskService(TaskRepository repository) {
        this.repository = repository;
    }

    /**
     * Crea una tarea a partir del DTO de entrada y el projectId del PATH. El TaskMapper pasa por la
     * factory Task.crear (status=TODO, id=null, regla "dueDate no en el pasado"); el repositorio le
     * asigna el id en save. La checked sube al advice si el título o la fecha no cumplen (-> 400).
     */
    public Task crear(TaskRequest request, Long projectId) throws TaskValidationException {
        Task nueva = TaskMapper.aEntidadNueva(request, projectId);
        return repository.save(nueva);
    }

    /**
     * Reemplazo COMPLETO (PUT): busca la tarea (404 si no existe), y arma una tarea rehidratada con el
     * MISMO id, conservando status y projectId actuales; el resto viene del request. save hace upsert.
     */
    public Task reemplazar(Long id, TaskRequest request) throws TaskValidationException {
        Task actual = repository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
        Task reemplazo = TaskMapper.aReemplazo(id, actual.getStatus(), actual.getProjectId(), request);
        return repository.save(reemplazo);
    }

    /**
     * Elimina una tarea (DELETE): existe -> borra (204 en el controller); no existe -> TaskNotFound
     * -> el advice responde 404. El findById previo hace explícito el "no existe" (vía Optional).
     */
    public void eliminar(Long id) {
        repository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
        repository.deleteById(id);
    }

    /**
     * Cambia el estado (PATCH): busca la tarea (404 si no existe) y aplica setStatus, que puede lanzar
     * la CHECKED TaskValidationException por la regla "no DONE sin assignee". La CAPTURA y la TRADUCE
     * a la unchecked TaskStateException -> el advice la mapea a 422. El dominio (setStatus) no se toca.
     */
    public Task cambiarStatus(Long id, TaskStatus nuevoStatus) {
        Task task = repository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
        try {
            task.setStatus(nuevoStatus);
        } catch (TaskValidationException e) {
            throw new TaskStateException(e.getMessage());
        }
        return repository.save(task);
    }

    /**
     * Cambia el responsable de una tarea existente. Una tarea terminada conserva a quien la terminó.
     */
    public Task reasignar(Task tarea, Long assigneeId) {
        if (tarea.getStatus() == TaskStatus.DONE) {
            throw new TaskStateException("No se puede reasignar una tarea terminada.");
        }
        tarea.setAssigneeId(assigneeId);
        return repository.save(tarea);
    }

    /**
     * Completa una tarea (la pasa a DONE). DELEGA en cambiarStatus(id, DONE): un
     * solo camino para "cambiar de estado", que además hereda la traducción a 422.
     */
    public Task completar(Long id) {
        return cambiarStatus(id, TaskStatus.DONE);
    }

    /**
     * Lista todas las tareas ordenadas con la estrategia POR_URGENCIA (reuso LITERAL de la Strategy de
     * TaskOrders): vencidas primero, luego prioridad HIGH->LOW, luego fecha ascendente (nulls al final).
     */
    public List<Task> listar() {
        return repository.findAll().stream()
                .sorted(TaskOrders.POR_URGENCIA)
                .toList();
    }

    /** Filtra las tareas por estado (?status=). '==' entre enums es seguro. */
    public List<Task> porEstado(TaskStatus status) {
        return repository.findAll().stream()
                .filter(t -> t.getStatus() == status)
                .toList();
    }

    /**
     * Tareas vencidas de todos los proyectos (GET /tasks/overdue). La regla es la del
     * dominio, Task.estaVencida(); el orden, TaskOrders.POR_FECHA: la más vencida primero.
     */
    public List<Task> vencidas() {
        return repository.findAll().stream()
                .filter(Task::estaVencida)
                .sorted(TaskOrders.POR_FECHA)
                .toList();
    }

    /** Tareas sin responsable, ordenadas por fecha. */
    public List<Task> sinResponsable() {
        return repository.findAll().stream()
                .filter(ReportService.SIN_ASIGNAR)
                .sorted(TaskOrders.POR_FECHA)
                .toList();
    }

    /** Busca una tarea por id: delega en el repositorio y deja subir el Optional TAL CUAL. */
    public Optional<Task> buscarPorId(Long id) {
        return repository.findById(id);
    }

    /** Filtro por prioridad (?priority=): MISMO patrón que porEstado. */
    public List<Task> porPrioridad(Priority priority) {
        return repository.findAll().stream()
                .filter(t -> t.getPriority() == priority)
                .toList();
    }
}


[cost: 1% used · $0.30 left]
```

</details>


---

<sub>10s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java`

<details>
<summary>91 lines</summary>

```
package com.taskflow.slice;

import com.taskflow.controller.TaskController;
import com.taskflow.exception.TaskStateException;
import com.taskflow.exception.TaskValidationException;
import com.taskflow.model.Priority;
import com.taskflow.model.Task;
import com.taskflow.model.TaskStatus;
import com.taskflow.security.JwtAuthenticationFilter;
import com.taskflow.service.ProjectService;
import com.taskflow.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Slice web de PATCH /tasks/{id}/assignee. */
@WebMvcTest(TaskController.class)
@AutoConfigureMockMvc(addFilters = false)
class ReasignarTareaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TaskService taskService;

    @MockitoBean
    private ProjectService projectService;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void patchAssignee_tareaExistente_devuelve200ConResponsable() throws Exception {
        Task tarea = tarea(4L, TaskStatus.TODO, 2L);
        when(taskService.buscarPorId(4L)).thenReturn(Optional.of(tarea));
        when(taskService.reasignar(tarea, 2L)).thenReturn(tarea);

        mockMvc.perform(patch("/tasks/4/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(2));
    }

    @Test
    void patchAssignee_tareaTerminada_devuelve422() throws Exception {
        Task tarea = tarea(4L, TaskStatus.DONE, 3L);
        when(taskService.buscarPorId(4L)).thenReturn(Optional.of(tarea));
        doThrow(new TaskStateException("No se puede reasignar una tarea terminada."))
                .when(taskService).reasignar(tarea, 2L);

        mockMvc.perform(patch("/tasks/4/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":2}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("No se puede reasignar una tarea terminada."));
    }

    @Test
    void patchAssignee_tareaInexistente_devuelve404() throws Exception {
        when(taskService.buscarPorId(99L)).thenReturn(Optional.empty());

        mockMvc.perform(patch("/tasks/99/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":2}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchAssignee_sinAssigneeId_devuelve400YSinReasignar() throws Exception {
        mockMvc.perform(patch("/tasks/6/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value(containsString("assigneeId")));

        mockMvc.perform(patch("/tasks/6/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value(containsString("assigneeId")));

        verify(taskService, never()).reasignar(any(Task.class), any(Long.class));
    }

    private Task tarea(Long id, TaskStatus status, Long assigneeId) throws TaskValidationException {
        return new Task(id, "Tarea de prueba", "Descripción", status,
                Priority.MED, 1L, assigneeId, null);
    }
}


[cost: 1% used · $0.30 left]
```

</details>


---

<sub>10s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java`

<details>
<summary>47 lines</summary>

```
package com.taskflow.unit;

import com.taskflow.exception.TaskStateException;
import com.taskflow.exception.TaskValidationException;
import com.taskflow.model.Priority;
import com.taskflow.model.Task;
import com.taskflow.model.TaskStatus;
import com.taskflow.repository.TaskRepository;
import com.taskflow.service.TaskService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Unit de TaskService.reasignar: repositorio mockeado y entidades reales. */
@ExtendWith(MockitoExtension.class)
class ReasignarTareaServiceTest {

    @Mock
    private TaskRepository repository;

    @InjectMocks
    private TaskService service;

    @Test
    void reasignar_tareaPendiente_guardaElNuevoResponsable() throws TaskValidationException {
        Task tarea = new Task(1L, "Tarea pendiente", "Descripción", TaskStatus.TODO,
                Priority.MED, 1L, null, null);

        service.reasignar(tarea, 2L);

        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(repository).save(captor.capture());
        assertSame(tarea, captor.getValue());
        assertEquals(2L, captor.getValue().getAssigneeId());
    }

    @Test
    void reasignar_tareaTerminada_lanzaExcepcionYSinGuardar() throws TaskValidationException {
        Task tarea = new Task(1L, "Tarea terminada", "Descripción", TaskStatus.DONE,
                Priority.MED, 1L, 3L, null);

        TaskStateException exception = assertThrows(TaskStateException.class,
                () -> service.reasignar(tarea, 2L));

        assertEquals("No se puede reasignar una tarea terminada.", exception.getMessage());
        verify(repository, never()).save(tarea);
    }
}


[cost: 1% used · $0.30 left]
```

</details>


---

<sub>10s</sub>

### `rg`

**setAssigneeId|TaskStateException|buscarPorId\\(id\\)**

`"setAssigneeId|TaskStateException|buscarPorId\(id\)" in *.java (src/main/java/com/taskflow, src/test/java/com/taskflow)`

<details>
<summary>43 matches</summary>

```
[grep content: 32 matches across 11 file(s) under /home/bruno/academia/taskflow-copilot-brunoanc/src; delimited groups]

test/java/com/taskflow/unit/ReasignarTareaServiceTest.java (2 match(es)):
  3: import com.taskflow.exception.TaskStateException;
  51:         TaskStateException exception = assertThrows(TaskStateException.class,

test/java/com/taskflow/unit/TaskServiceTest.java (4 match(es)):
  5: import com.taskflow.exception.TaskStateException;
  122:         void cambiarStatus_sinAssignee_lanzaTaskStateExceptionYNoGuarda() {
  123:             // Sin assignee, setStatus(DONE) lanza la checked; cambiarStatus la TRADUCE a TaskStateException.
  128:             assertThrows(TaskStateException.class,

main/java/com/taskflow/advice/GlobalExceptionHandler.java (4 match(es)):
  6: import com.taskflow.exception.TaskStateException;
  86:      * de setStatus a esta TaskStateException. Es la distinción de diseño frente al 400.
  88:     @ExceptionHandler(TaskStateException.class)
  89:     public ResponseEntity<ErrorResponse> handleState(TaskStateException ex) {

main/java/com/taskflow/controller/ProjectController.java (3 match(es)):
  65:         Project proyecto = projectService.buscarPorId(id)
  75:         Project proyecto = projectService.buscarPorId(id)
  91:         projectService.buscarPorId(id)

test/java/com/taskflow/slice/TaskControllerTest.java (3 match(es)):
  5: import com.taskflow.exception.TaskStateException;
  189:         // El service (mockeado) traduce la regla a TaskStateException; el advice la mapea a 422.
  191:                 .thenThrow(new TaskStateException("No se puede marcar DONE sin responsable."));

main/java/com/taskflow/controller/TaskController.java (3 match(es)):
  96:         Task task = taskService.buscarPorId(id)
  144:      * 422 si la regla de estado lo prohíbe (DONE sin assignee), vía TaskStateException.
  161:         Task tarea = taskService.buscarPorId(id)

main/java/com/taskflow/exception/TaskStateException.java (3 match(es)):
  4:  * TaskStateException — el request está BIEN FORMADO, pero el ESTADO del dominio no permite la
  17: public class TaskStateException extends RuntimeException {
  19:     public TaskStateException(String mensaje) {

test/java/com/taskflow/slice/ReasignarTareaControllerTest.java (2 match(es)):
  4: import com.taskflow.exception.TaskStateException;
  67:         doThrow(new TaskStateException("No se puede reasignar una tarea terminada."))

main/java/com/taskflow/exception/TaskValidationException.java:10:  * cambiarStatus la convierte en TaskStateException -> 422).

main/java/com/taskflow/service/TaskService.java (6 match(es)):
  5: import com.taskflow.exception.TaskStateException;
  27:  *     TaskStateException -> el advice la mapea a 422. Sin tocar el dominio.
  76:      * a la unchecked TaskStateException -> el advice la mapea a 422. El dominio (setStatus) no se toca.
  84:             throw new TaskStateException(e.getMessage());
  94:             throw new TaskStateException("No se puede reasignar una tarea terminada.");
  96:         tarea.setAssigneeId(assigneeId);

main/java/com/taskflow/model/Task.java:223:     public void setAssigneeId(Long assigneeId) {

[cost: 1% used · $0.30 left]
```

</details>


---

<sub>18s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/model/Task.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/model/Task.java (lines 190-245)`

<details>
<summary>47 lines</summary>

```

    public LocalDate getDueDate() {
        return dueDate;
    }

    /**
     * Navega al proyecto asociado (asociación de solo lectura). Fuera de una sesión JPA abierta puede
     * lanzar LazyInitializationException (por eso la API expone DTOs, no la entidad). En el runtime
     * nadie del camino principal lo usa; existe para NAVEGAR cuando haga falta.
     */
    public Project getProject() {
        return project;
    }

    // ---- Setters SOLO donde el dominio muta ----

    /**
     * Cambia el estado aplicando la regla de negocio: no se puede pasar a DONE una tarea sin
     * responsable (assigneeId). La regla vive AQUÍ, no en el servicio ni en el controller.
     */
    public void setStatus(TaskStatus status) throws TaskValidationException {
        if (status == TaskStatus.DONE && assigneeId == null) {
            throw new TaskValidationException(
                    "No se puede marcar como " + TaskStatus.DONE
                            + " una tarea sin responsable: \"" + title + "\".");
        }
        this.status = status;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public void setAssigneeId(Long assigneeId) {
        this.assigneeId = assigneeId;
    }

    // ---- Identidad de ENTIDAD por id (literalmente lo que hace JPA) ----

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Task otra = (Task) o;
        return Objects.equals(id, otra.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }


[cost: 1% used · $0.30 left]
```

</details>


---

<sub>18s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskStatusUpdateRequest.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskStatusUpdateRequest.java`

<details>
<summary>18 lines</summary>

```
package com.taskflow.dto;

import com.taskflow.model.TaskStatus;
import jakarta.validation.constraints.NotNull;

/**
 * TaskStatusUpdateRequest — el cuerpo del PATCH /tasks/{id}/status. Un DTO por OPERACIÓN: el
 * único campo que este endpoint puede tocar es el estado. Es la respuesta al riesgo del PUT: en vez
 * de reemplazar TODA la tarea para cambiar un campo, un DTO chico y preciso.
 *
 * @NotNull sobre el enum: si el JSON trae {"status": null} o no trae la clave, la validación da 400.
 * OJO al orden parseo -> validación: {"status":"FINISHED"} (valor que no matchea el enum) NUNCA llega
 * a @NotNull; truena antes, en la deserialización de Jackson (HttpMessageNotReadableException -> 400).
 */
public record TaskStatusUpdateRequest(

        @NotNull(message = "El estado es obligatorio.")
        TaskStatus status
) {
}


[cost: 1% used · $0.30 left]
```

</details>


---

<sub>18s</sub>

### `view` — Failed

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/security/SecurityConfig.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/security/SecurityConfig.java`

```
Path does not exist
```


---

<sub>18s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/advice/GlobalExceptionHandler.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/advice/GlobalExceptionHandler.java (lines 70-110)`

<details>
<summary>38 lines</summary>

```
        return construir(HttpStatus.BAD_REQUEST, "La validación de la petición falló.", errores);
    }

    /**
     * 400 — JSON malformado o valor ilegible (una coma de más, un enum que no matchea como
     * {"status":"FINISHED"}). Ocurre en la DESERIALIZACIÓN, ANTES de @Valid: por eso el parseo NUNCA
     * dispara la validación (parseo != validación). Handler EXPLÍCITO de esta excepción DE Spring.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        return construir(HttpStatus.BAD_REQUEST, "JSON malformado o valor ilegible.", List.of());
    }

    /**
     * 422 — el request es sintácticamente impecable, pero el ESTADO del dominio no permite la
     * operación ("no DONE sin assignee"). TaskService.cambiarStatus tradujo la TaskValidationException
     * de setStatus a esta TaskStateException. Es la distinción de diseño frente al 400.
     */
    @ExceptionHandler(TaskStateException.class)
    public ResponseEntity<ErrorResponse> handleState(TaskStateException ex) {
        return construir(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), List.of());
    }

    /**
     * 409 — username duplicado al registrar. El request es válido, pero choca con el estado
     * actual del recurso (username único). AuthService.register lanza UsernameAlreadyExistsException.
     */
    @ExceptionHandler(UsernameAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> handleUsernameExists(UsernameAlreadyExistsException ex) {
        return construir(HttpStatus.CONFLICT, ex.getMessage(), List.of());
    }

    /**
     * 401 — credenciales inválidas en el login. El AuthenticationManager lanza
     * BadCredentialsException DENTRO del controller /auth/login (endpoint público), así que SÍ llega
     * al advice (contraste con las excepciones del filtro JWT, que corren antes del DispatcherServlet
     * y este advice NO ve). No se filtra si falló el usuario o el password: mensaje genérico a propósito.
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex) {
        return construir(HttpStatus.UNAUTHORIZED, "Credenciales inválidas.", List.of());

[cost: 1% used · $0.30 left]
```

</details>


---

<sub>18s</sub>

### `rg`

**PATCH /tasks/.\*/assignee|assigneeId.\*null|sin token|Unauthorized|401**

`"PATCH /tasks/.*/assignee|assigneeId.*null|sin token|Unauthorized|401" in *.java (src/test/java)`

<details>
<summary>34 matches</summary>

```
[grep content: 25 matches across 9 file(s) under /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow; delimited groups]

unit/TaskServiceTest.java (2 match(es)):
  228:     /** Fabrica una Task de rehidratación REAL (dato, no mock). assigneeId null = sin responsable. */
  231:             return new Task(id, title, "desc", TaskStatus.TODO, Priority.MED, PROYECTO, assigneeId, null);

unit/ReportServiceTest.java:139:             return new Task(null, title, "desc", status, priority, 1L, assigneeId, null);

integration/AuthControllerTest.java (3 match(es)):
  91:     void login_passwordMalo_devuelve401() throws Exception {
  99:                 .andExpect(status().isUnauthorized())
  100:                 .andExpect(jsonPath("$.status").value(401));

slice/TaskControllerTest.java (2 match(es)):
  51:  *      donde vive, en integration/. Sin esto, el slice aplica la seguridad default de Boot y TODO da 401.
  118:                 .andExpect(jsonPath("$[0].assigneeId").value(nullValue()));

integration/SecurityRulesTest.java (10 match(es)):
  26:  * Cierra la tabla 401 vs 403 con evidencia (sin token 401; con token 200; luis no-owner 403; owner/admin
  27:  * 204), más un parametrizado de rutas protegidas sin token.
  52:      * Rutas protegidas SIN token -> 401, en un solo parametrizado. Cada ruta
  55:     @ParameterizedTest(name = "GET {0} sin token → 401")
  57:     void rutaProtegida_sinToken_devuelve401(String ruta) throws Exception {
  59:                 .andExpect(status().isUnauthorized());
  71:         // luis (USER) no es owner del proyecto 1 (es de ana) ni ADMIN -> 403 (NO 401: la API sabe quién es).
  93:      * JWT; el try/catch del filtro responde 401 (no 500).
  96:     void getProjects_conTokenManipulado_devuelve401() throws Exception {
  103:                 .andExpect(status().isUnauthorized());

slice/ProjectControllerTest.java:39:  * La seguridad (owner/ADMIN en el DELETE, 401/403) NO se prueba aquí: vive en integration/SecurityRulesTest

slice/ReasignarTareaControllerTest.java (2 match(es)):
  33: /** Slice web de PATCH /tasks/{id}/assignee. */
  106:                 Priority.MED, 1L, assigneeId, null);

integration/InfoControllerTest.java (2 match(es)):
  21:  * anyRequest().authenticated() y responde 401 -> el test ROJO obliga a añadir el permitAll (TDD
  36:         // SIN header Authorization: /info debe ser público (permitAll). Si falta la regla -> 401 y el test cae.

integration/ProjectSummarySecurityTest.java (2 match(es)):
  22:     void getResumen_sinToken_devuelve401() throws Exception {
  24:                 .andExpect(status().isUnauthorized());

[cost: 1% used · $0.30 left]
```

</details>


---

<sub>26s</sub>

### `glob`

**\*\*/\*Security\*Config\*.java**

`"**/*Security*Config*.java" in src/main/java`

```
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java

[cost: 1% used · $0.30 left]
```


---

<sub>26s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/integration/SecurityRulesTest.java.**

`/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/integration/SecurityRulesTest.java`

<details>
<summary>95 lines</summary>

```
package com.taskflow.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * SecurityRulesTest — INTEGRACIÓN: la seguridad se prueba DONDE VIVE (decisión de diseño: el
 * slice NO prueba seguridad — la prueba el contexto completo con token real). Patrón: TOKEN
 * REAL en el setup (login vía MockMvc contra los usuarios semilla) con el helper tokenDe. NO se usa
 * @WithMockUser porque brincaría el filtro JWT, justo la pieza que se quiere probar.
 *
 * Cierra la tabla 401 vs 403 con evidencia (sin token 401; con token 200; luis no-owner 403; owner/admin
 * 204), más un parametrizado de rutas protegidas sin token.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityRulesTest {

    @Autowired
    private MockMvc mockMvc;

    /** Helper: login real contra un usuario semilla; devuelve su JWT. */
    private String tokenDe(String username, String password) throws Exception {
        String body = """
                { "username": "%s", "password": "%s" }
                """.formatted(username, password);
        String json = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.token");
    }

    /**
     * Rutas protegidas SIN token -> 401, en un solo parametrizado. Cada ruta
     * es un test independiente en el reporte; añadir una ruta protegida = añadir un string, no un método.
     */
    @ParameterizedTest(name = "GET {0} sin token → 401")
    @ValueSource(strings = {"/projects", "/tasks", "/projects/1/tasks"})
    void rutaProtegida_sinToken_devuelve401(String ruta) throws Exception {
        mockMvc.perform(get(ruta))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getProjects_conTokenDeAna_devuelve200() throws Exception {
        String token = tokenDe("ana", "ana123");
        mockMvc.perform(get("/projects").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void deleteProject_comoLuisNoOwner_devuelve403() throws Exception {
        // luis (USER) no es owner del proyecto 1 (es de ana) ni ADMIN -> 403 (NO 401: la API sabe quién es).
        String token = tokenDe("luis", "luis123");
        mockMvc.perform(delete("/projects/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteProject_comoAnaOwner_devuelve204() throws Exception {
        String token = tokenDe("ana", "ana123");
        mockMvc.perform(delete("/projects/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteProject_comoAdmin_devuelve204() throws Exception {
        String token = tokenDe("admin", "admin123");
        mockMvc.perform(delete("/projects/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    /**
     * Token MANIPULADO: se altera un carácter de la firma. El parser lanza DENTRO del filtro
     * JWT; el try/catch del filtro responde 401 (no 500).
     */
    @Test
    void getProjects_conTokenManipulado_devuelve401() throws Exception {
        String token = tokenDe("ana", "ana123");
        String[] parts = token.split("\\.");
        char[] firma = parts[2].toCharArray();
        firma[0] = (firma[0] == 'A') ? 'B' : 'A';
        String manipulado = parts[0] + "." + parts[1] + "." + new String(firma);
        mockMvc.perform(get("/projects").header("Authorization", "Bearer " + manipulado))
                .andExpect(status().isUnauthorized());
    }
}


[cost: 1% used · $0.30 left]
```

</details>


---

<sub>26s</sub>

### `rg`

**@PatchMapping|permitAll|anyRequest\\(\\)\\.authenticated**

`"@PatchMapping|permitAll|anyRequest\(\)\.authenticated" in *.java (src/main/java/com/taskflow)`

<details>
<summary>15 matches</summary>

```
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:51:     * anyRequest().authenticated() SIEMPRE al final (declararlo antes de un permitAll ->
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:64:                // anyRequest().authenticated() -> 401, y el navegador cancela la peticion real.
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:76:                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:85:                                "/", "/*.html", "/css/**", "/js/**", "/favicon.ico").permitAll()
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:87:                        .requestMatchers("/auth/**").permitAll()
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:90:                        // heredaría anyRequest().authenticated() -> 401 sin token, y el smoke test
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:92:                        .requestMatchers("/info").permitAll()
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:93:                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:94:                        .requestMatchers("/h2-console/**").permitAll()
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/config/SecurityConfig.java:96:                        .anyRequest().authenticated())
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/InfoController.java:21: * OJO seguridad: sin la línea permitAll("/info") en SecurityConfig, este endpoint hereda
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/InfoController.java:22: * anyRequest().authenticated() y responde 401 sin token — el curl del deploy fallaría. El test de
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/TaskController.java:148:    @PatchMapping("/tasks/{id}/status")
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/TaskController.java:158:    @PatchMapping("/tasks/{id}/assignee")

[cost: 1% used · $0.30 left]
```

</details>


---

<sub>31s</sub>

### `rg`

**patchAssignee\_sinAssigneeId|verify\\(taskService, never|import static org.mockito.ArgumentMatchers.eq|void patchAssignee\_tareaInexistente|void patchAssignee\_tareaTerminada**

`"patchAssignee_sinAssigneeId|verify\(taskService, never|import static org.mockito.ArgumentMatchers.eq|void patchAssignee_tareaInexistente|void patchAssignee_tareaTerminada" (src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java)`

<details>
<summary>6 matches</summary>

```
/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java:23:import static org.mockito.ArgumentMatchers.eq;
/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java:64:    void patchAssignee_tareaTerminada_devuelve422() throws Exception {
/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java:78:    void patchAssignee_tareaInexistente_devuelve404() throws Exception {
/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java:88:    void patchAssignee_sinAssigneeId_devuelve400YSinReasignar() throws Exception {
/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java:101:        verify(taskService, never()).reasignar(any(Task.class), any(Long.class));

[cost: 2% used · $0.29 left]
```

</details>


---

<sub>43s</sub>

### Copilot

| # | Gravedad | Archivo:línea | Punto de la checklist | Qué pasa | Qué harías |
|---|---|---|---|---|---|
| 1 | Corregir | `ReasignarTareaControllerTest.java:88-101` | 7. Tests | La verificación usa `any(Long.class)`, que no coincide con `null`. Si se quitara `@NotNull`, el caso `{}` podría llamar a `reasignar(..., null)` y el test no lo detectaría; tampoco se prueba explícitamente `{"assigneeId":null}`. | Probar el cuerpo con `assigneeId: null` y verificar que no haya llamada usando un matcher que también acepte `null`. |
| 2 | Sugerencia | `ReasignarTareaControllerTest.java:33, 39-60` | 7. Tests | El slice desactiva los filtros y simula el service, así que no cubre el `401` sin token ni la persistencia comprobada con un `GET` posterior, ambos incluidos en el resultado esperado. | Cubrir esos casos en la verificación de integración o smoke correspondiente. |

**Casos sin test:** `assigneeId: null` explícito; `401` al llamar `PATCH` sin token; persistencia verificada con `GET /tasks/4` después del `PATCH`.

Veredicto: CAMBIOS PEDIDOS

---

<sub>Generated by [GitHub Copilot CLI](https://github.com/features/copilot/cli)</sub>
