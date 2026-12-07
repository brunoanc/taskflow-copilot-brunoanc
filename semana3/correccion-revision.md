# Copilot CLI Session

> [!NOTE]
> - **Session ID:** `584058a8-d775-4b41-9b63-034a62694853`  
> - **Started:** 12/7/2026, 12:20:23 PM  
> - **Duration:** 46s  
> - **Exported:** 12/7/2026, 12:21:10 PM  

---

<sub>2s</sub>

### User

Lee semana3/revision.md y aplica solo los hallazgos 1 de su tabla. Puedes cambiar los tests que agregaste en esta rama (git diff main); no modifiques los tests que ya estaban en main. Al terminar corre mvn -q test.

---

<sub>5s</sub>

### `skill`

**crear-endpoint-taskflow**

<details>
<summary>Arguments</summary>

```json
{
  "skill": "crear-endpoint-taskflow"
}
```

</details>

```
Skill "crear-endpoint-taskflow" loaded successfully. Follow the instructions in the skill context.

[cost: 0% used · $0.30 left]
```


---

<sub>9s</sub>

### Copilot

Voy a identificar el hallazgo 1 y separar con precisión los cambios de esta rama de los que ya están en `main`; después aplicaré solo ese alcance y ejecutaré la suite solicitada.

---

<sub>9s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md.**

`/home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md`

```
File too large to read at once (62.6 KB). Consider using the rg tool to search within the file, or view with view_range to read specific sections.

[cost: 1% used · $0.30 left]
```


---

<sub>9s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/.github/skills/crear-endpoint-taskflow/plantillas.md.**

`/home/bruno/academia/taskflow-copilot-brunoanc/.github/skills/crear-endpoint-taskflow/plantillas.md`

<details>
<summary>168 lines</summary>

````
# Plantillas de la skill `crear-endpoint-taskflow`

> **Ejemplo, no el endpoint que te piden.** Todo este archivo implementa un endpoint inventado,
> `GET /projects/{id}/carga`, que cuenta cuántas tareas de un proyecto tienen responsable y cuántas
> no. Úsalo para copiar la **forma** (anotaciones, imports, nombres, estructura de los tests), no el
> contenido. El código de este archivo compila y sus tests pasan contra `taskflow-api` (verificado
> con Spring Boot 3.5.3).

Respuesta del ejemplo:

```json
{"projectId":1,"conResponsable":4,"sinResponsable":1}
```

## 1. DTO de salida — `src/main/java/com/taskflow/dto/CargaProyectoResponse.java`

```java
package com.taskflow.dto;

/**
 * CargaProyectoResponse — contrato de salida de GET /projects/{id}/carga.
 * Un record: Jackson lo serializa por sus componentes, en este orden.
 */
public record CargaProyectoResponse(
        Long projectId,
        long conResponsable,
        long sinResponsable
) {
}
```

## 2. Mapper — método nuevo en `src/main/java/com/taskflow/mapper/ProjectMapper.java`

```java
    /** Conteos ya calculados por el service -> DTO de salida de GET /projects/{id}/carga. */
    public static CargaProyectoResponse aCarga(Long projectId, long conResponsable, long sinResponsable) {
        return new CargaProyectoResponse(projectId, conResponsable, sinResponsable);
    }
```

(y el import `com.taskflow.dto.CargaProyectoResponse` arriba del archivo).

## 3. Service — método nuevo en `src/main/java/com/taskflow/service/ProjectService.java`

`ProjectService` ya tiene `taskRepository`: no hace falta inyectar nada nuevo. Recibe el proyecto ya
encontrado (el 404 lo resuelve el controller, como en `GET /projects/{id}/tasks`).

```java
    /**
     * Carga de un proyecto: cuántas de sus tareas tienen responsable y cuántas no.
     * Reutiliza ReportService.SIN_ASIGNAR (no reescribe la regla).
     */
    public CargaProyectoResponse carga(Project proyecto) {
        List<Task> tareas = taskRepository.findByProjectId(proyecto.getId());
        long sinResponsable = tareas.stream().filter(ReportService.SIN_ASIGNAR).count();
        return ProjectMapper.aCarga(proyecto.getId(), tareas.size() - sinResponsable, sinResponsable);
    }
```

(imports: `com.taskflow.dto.CargaProyectoResponse`, `com.taskflow.mapper.ProjectMapper`).

## 4. Controller — método nuevo en `src/main/java/com/taskflow/controller/ProjectController.java`

```java
    /** GET /projects/{id}/carga — 200 con los conteos; 404 uniforme si el proyecto no existe. */
    @Operation(summary = "Carga de un proyecto",
            description = "Cuántas tareas del proyecto tienen responsable y cuántas no. 404 si el proyecto no existe.")
    @GetMapping("/projects/{id}/carga")
    public CargaProyectoResponse getCarga(@PathVariable("id") Long id) {
        Project proyecto = projectService.buscarPorId(id)
                .orElseThrow(() -> new ProjectNotFoundException(id));
        return projectService.carga(proyecto);
    }
```

(import: `com.taskflow.dto.CargaProyectoResponse`; `Project` y `ProjectNotFoundException` ya están importados).

## 5. Test unitario (clase nueva) — `src/test/java/com/taskflow/unit/CargaProyectoServiceTest.java`

```java
package com.taskflow.unit;

import com.taskflow.dto.CargaProyectoResponse;
import com.taskflow.exception.TaskValidationException;
import com.taskflow.model.Priority;
import com.taskflow.model.Project;
import com.taskflow.model.Task;
import com.taskflow.model.TaskStatus;
import com.taskflow.repository.ProjectRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/** Unit de ProjectService.carga: sin Spring, repositorios mockeados, tareas reales. */
@ExtendWith(MockitoExtension.class)
class CargaProyectoServiceTest {

    // Un @Mock por CADA dependencia del constructor de ProjectService.
    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ProjectService service;

    private final Project proyecto = new Project(1L, "Plataforma", "d", 1L, null);

    @Test
    void carga_cuentaConYSinResponsable() throws TaskValidationException {
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(
                tarea(1L, 1L), tarea(2L, null), tarea(3L, 2L)));

        // 3 tareas y solo la 2 sin responsable -> 2 con, 1 sin (contado a mano, no copiado del código)
        assertEquals(new CargaProyectoResponse(1L, 2, 1), service.carga(proyecto));
    }

    @Test
    void carga_proyectoSinTareas_todoEnCero() {
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of());

        assertEquals(new CargaProyectoResponse(1L, 0, 0), service.carga(proyecto));
    }

    private Task tarea(Long id, Long assigneeId) throws TaskValidationException {
        return new Task(id, "Tarea " + id, "d", TaskStatus.TODO, Priority.MED, 1L, assigneeId, null);
    }
}
```

## 6. Test slice (clase nueva) — `src/test/java/com/taskflow/slice/CargaProyectoControllerTest.java`

```java
package com.taskflow.slice;

import com.taskflow.controller.ProjectController;
import com.taskflow.dto.CargaProyectoResponse;
import com.taskflow.model.Project;
import com.taskflow.security.JwtAuthenticationFilter;
import com.taskflow.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Slice web de GET /projects/{id}/carga: solo la capa HTTP; la lógica se prueba en el unit. */
@WebMvcTest(ProjectController.class)
@AutoConfigureMockMvc(addFilters = false)   // la seguridad se prueba en integration/, no aquí
class CargaProyectoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectService projectService;

    // Sin este mock el slice intenta crear el filtro JWT real y falla por JwtService.
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void getCarga_existente_devuelve200ConCadaCampo() throws Exception {
        when(projectService.buscarPorId(1L)).thenReturn(Optional.of(new Project(1L, "Plataforma", "d", 1L, null)));
        when(projectService.carga(any(Project.class))).thenReturn(new CargaProyectoResponse(1L, 4, 1));

        mockMvc.perform(get("/projects/1/carga"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.conResponsable").value(4))
                .andExpect(jsonPath("$.sinResponsable").value(1));
    }

    @Test
    void getCarga_proyectoInexistente_devuelve404() throws Exception {
        when(projectService.buscarPorId(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/projects/99/carga"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
```

## 7. Comprobar

```powershell
mvn -q test
```

Termina sin líneas `[ERROR]` y con código de salida 0. `git status --porcelain src/test` muestra solo
líneas que empiezan por `??` (archivos nuevos): ningún test existente cambió.


[cost: 1% used · $0.30 left]
````

</details>


---

<sub>9s</sub>

### `bash`

**Inspeccionar cambios frente a main**

`$ git status --short && git diff --stat main && git diff --name-status main`

<details>
<summary>23 lines</summary>

```
 semana3/creditos.txt                               |    2 +
 semana3/proyecto-final.diff                        |  249 ++
 semana3/revision.md                                | 1603 ++++++++++++
 semana3/sesion-implementacion.md                   | 2638 ++++++++++++++++++++
 specs/assignee.md                                  |   92 +
 .../com/taskflow/controller/TaskController.java    |   13 +
 .../taskflow/dto/TaskAssigneeUpdateRequest.java    |   16 +
 .../java/com/taskflow/service/TaskService.java     |   11 +
 .../slice/ReasignarTareaControllerTest.java        |  108 +
 .../taskflow/unit/ReasignarTareaServiceTest.java   |   57 +
 10 files changed, 4789 insertions(+)
A	semana3/creditos.txt
A	semana3/proyecto-final.diff
A	semana3/revision.md
A	semana3/sesion-implementacion.md
A	specs/assignee.md
M	src/main/java/com/taskflow/controller/TaskController.java
A	src/main/java/com/taskflow/dto/TaskAssigneeUpdateRequest.java
M	src/main/java/com/taskflow/service/TaskService.java
A	src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java
A	src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java
<shellId: 0 completed with exit code 0>

[cost: 1% used · $0.30 left]
```

</details>


---

<sub>11s</sub>

### `rg`

**(?i)(hallazgo|tabla de hallazgos|hallazgos)**

`"(?i)(hallazgo|tabla de hallazgos|hallazgos)" (semana3/revision.md)`

```
No matches found.

[cost: 1% used · $0.30 left]
```


---

<sub>11s</sub>

### `bash`

**Leer implementación y tests propios de la rama**

`$ git diff main -- src/main/java/com/taskflow/controller/TaskController.java src/main/java/com/taskflow/service/TaskService.java src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java`

<details>
<summary>227 lines</summary>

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
<shellId: 1 completed with exit code 0>

[cost: 1% used · $0.30 left]
```

</details>


---

<sub>15s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md.**

`/home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md (lines 1-220)`

````diff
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

[cost: 1% used · $0.30 left]
````


---

<sub>15s</sub>

### `rg`

**\\|\\s\*(ID|#|N°|Nº|Número|Hallazgo|Prioridad|Severidad|Archivo)\\s\*\\|**

`"\|\s*(ID|#|N°|Nº|Número|Hallazgo|Prioridad|Severidad|Archivo)\s*\|" (semana3/revision.md)`

```
/home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md:407:| # | Petición | Resultado |
/home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md:1592:| # | Gravedad | Archivo:línea | Punto de la checklist | Qué pasa | Qué harías |

[cost: 1% used · $0.30 left]
```


---

<sub>15s</sub>

### `rg`

**(?i)(tabla|hallaz|riesgo|incorrect|bug|defecto|recomiend|debería|debe correg)**

`"(?i)(tabla|hallaz|riesgo|incorrect|bug|defecto|recomiend|debería|debe correg)" (semana3/revision.md)`

```
/home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md:1220: * único campo que este endpoint puede tocar es el estado. Es la respuesta al riesgo del PUT: en vez
/home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md:1350:  26:  * Cierra la tabla 401 vs 403 con evidencia (sin token 401; con token 200; luis no-owner 403; owner/admin
/home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md:1437: * Cierra la tabla 401 vs 403 con evidencia (sin token 401; con token 200; luis no-owner 403; owner/admin

[cost: 1% used · $0.30 left]
```


---

<sub>18s</sub>

### `view`

**view the file at /home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md.**

`/home/bruno/academia/taskflow-copilot-brunoanc/semana3/revision.md (lines 1560-1603)`

````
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

[cost: 1% used · $0.30 left]
````


---

<sub>27s</sub>

### Copilot

El hallazgo 1 se limita al test slice nuevo: `any(Long.class)` no detecta argumentos `null` y falta probar `assigneeId: null` explícito. Voy a actualizar ese test para que el mock encuentre la tarea y la verificación también capture una llamada con `null`.

---

<sub>27s</sub>

### `apply_patch`

<details>
<summary>Arguments</summary>

```json
"*** Begin Patch\n*** Update File: src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java\n@@\n import static org.mockito.ArgumentMatchers.any;\n-import static org.mockito.ArgumentMatchers.eq;\n+import static org.mockito.ArgumentMatchers.nullable;\n@@\n     @Test\n     void patchAssignee_sinAssigneeId_devuelve400YSinReasignar() throws Exception {\n+        when(taskService.buscarPorId(6L)).thenReturn(Optional.of(tarea(6L, TaskStatus.TODO, 1L)));\n+\n         mockMvc.perform(patch(\"/tasks/6/assignee\")\n                         .contentType(MediaType.APPLICATION_JSON)\n                         .content(\"{}\"))\n                 .andExpect(status().isBadRequest())\n                 .andExpect(jsonPath(\"$.errors[0]\").value(containsString(\"assigneeId\")));\n \n+        mockMvc.perform(patch(\"/tasks/6/assignee\")\n+                        .contentType(MediaType.APPLICATION_JSON)\n+                        .content(\"{\\\"assigneeId\\\":null}\"))\n+                .andExpect(status().isBadRequest())\n+                .andExpect(jsonPath(\"$.errors[0]\").value(containsString(\"assigneeId\")));\n+\n         mockMvc.perform(patch(\"/tasks/6/assignee\")\n                         .contentType(MediaType.APPLICATION_JSON)\n                         .content(\"{\\\"assigneeId\\\":0}\"))\n                 .andExpect(status().isBadRequest())\n                 .andExpect(jsonPath(\"$.errors[0]\").value(containsString(\"assigneeId\")));\n \n-        verify(taskService, never()).reasignar(any(Task.class), any(Long.class));\n+        verify(taskService, never()).reasignar(any(Task.class), nullable(Long.class));\n     }\n*** End Patch\n"
```

</details>

```
Modified 1 file(s): /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java

[cost: 1% used · $0.30 left]
```


---

<sub>42s</sub>

### `bash`

**Ejecutar la suite de pruebas Maven**

`$ mvn -q test`

<details>
<summary>7 lines</summary>

```
Output too large to read at once (30.6 KB). Saved to: /tmp/1796667662285-copilot-tool-output-110164-3a2db142-b3a9-4cb1-8127-3775face8169.txt
Consider using tools like rg (for searching), head/tail (for viewing start/end), view with view_range (for specific sections), or jq (for JSON) to examine portions of the output.

Preview (first 500 chars):
12:20:56.693 [main] INFO org.springframework.test.context.support.AnnotationConfigContextLoaderUtils -- Could not detect default configuration classes for test class [com.taskflow.slice.ProjectControllerTest]: ProjectControllerTest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
12:20:56.866 [main] INFO org.springframework.boot.test.context.SpringBootTestContextBootstrapper -- Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication fo
<shellId: 2 completed with exit code 0>

[cost: 2% used · $0.30 left]
```

</details>


---

<sub>45s</sub>

### `bash`

**Verificar el diff final del test**

`$ git diff --check && git status --short && git diff -- src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java`

<details>
<summary>40 lines</summary>

```diff
 M src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java
diff --git a/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java b/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java
index 5caa85d..077a1d9 100644
--- a/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java
+++ b/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java
@@ -20,7 +20,7 @@ import org.springframework.test.web.servlet.MockMvc;
 import java.util.Optional;
 
 import static org.mockito.ArgumentMatchers.any;
-import static org.mockito.ArgumentMatchers.eq;
+import static org.mockito.ArgumentMatchers.nullable;
 import static org.mockito.Mockito.doThrow;
 import static org.mockito.Mockito.never;
 import static org.mockito.Mockito.verify;
@@ -86,19 +86,27 @@ class ReasignarTareaControllerTest {
 
     @Test
     void patchAssignee_sinAssigneeId_devuelve400YSinReasignar() throws Exception {
+        when(taskService.buscarPorId(6L)).thenReturn(Optional.of(tarea(6L, TaskStatus.TODO, 1L)));
+
         mockMvc.perform(patch("/tasks/6/assignee")
                         .contentType(MediaType.APPLICATION_JSON)
                         .content("{}"))
                 .andExpect(status().isBadRequest())
                 .andExpect(jsonPath("$.errors[0]").value(containsString("assigneeId")));
 
+        mockMvc.perform(patch("/tasks/6/assignee")
+                        .contentType(MediaType.APPLICATION_JSON)
+                        .content("{\"assigneeId\":null}"))
+                .andExpect(status().isBadRequest())
+                .andExpect(jsonPath("$.errors[0]").value(containsString("assigneeId")));
+
         mockMvc.perform(patch("/tasks/6/assignee")
                         .contentType(MediaType.APPLICATION_JSON)
                         .content("{\"assigneeId\":0}"))
                 .andExpect(status().isBadRequest())
                 .andExpect(jsonPath("$.errors[0]").value(containsString("assigneeId")));
 
-        verify(taskService, never()).reasignar(any(Task.class), any(Long.class));
+        verify(taskService, never()).reasignar(any(Task.class), nullable(Long.class));
     }
 
     private Task tarea(Long id, TaskStatus status, Long assigneeId) throws TaskValidationException {
<shellId: 3 completed with exit code 0>

[cost: 2% used · $0.29 left]
```

</details>


---

<sub>46s</sub>

### Copilot

Apliqué solo el hallazgo 1 en `ReasignarTareaControllerTest`: añadí el caso `assigneeId: null` y cambié la verificación para detectar llamadas con argumentos nulos. No modifiqué código de producción ni tests de `main`.

`mvn -q test` terminó correctamente.

---

<sub>Generated by [GitHub Copilot CLI](https://github.com/features/copilot/cli)</sub>
