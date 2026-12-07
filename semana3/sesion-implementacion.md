# Copilot CLI Session

> [!NOTE]
> - **Session ID:** `c06667a1-59bd-44c9-9579-43776e2ef032`  
> - **Started:** 12/7/2026, 12:12:55 PM  
> - **Duration:** 1m 44s  
> - **Exported:** 12/7/2026, 12:14:39 PM  

---

<sub>2s</sub>

### User

/crear-endpoint-taskflow Implementa la especificación specs/assignee.md. Síguela al pie de la letra: archivos, nombres, reglas y tests. Al terminar corre mvn -q test.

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

[cost: 1% used · $0.30 left]
```


---

<sub>9s</sub>

### Copilot

Voy a seguir la especificación y las plantillas del proyecto, revisar las piezas vecinas antes de editar y dejar intactos los cambios preexistentes.

---

<sub>9s</sub>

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


[cost: 1% used · $0.30 left]
````

</details>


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

### search_code_subagent (Completed)

### `read_file`

<details>
<summary>Arguments</summary>

```json
{
  "filePath": "/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md",
  "startLine": 1,
  "endLine": 200
}
```

</details>

<details>
<summary>77 lines</summary>

````
File: `/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md`. Lines 1 to 93 (93 lines total): 
```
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

```

[cost: 1% used · $0.30 left]
````

</details>


### `file_search`

**\*\*/assignee\*.md**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/assignee*.md"
}
```

</details>

```
1 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md

[cost: 1% used · $0.30 left]
```


### `grep_search`

**assignee**

<details>
<summary>Arguments</summary>

```json
{
  "query": "assignee",
  "isRegexp": false
}
```

</details>

<details>
<summary>64 lines</summary>

````
153 matches (more results are available)
```txt
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/postman/taskflow-api-v2.postman_collection.json" line=299>
    "raw": "{\n  \"title\": \"Tarea de prueba\",\n  \"description\": \"Con assignee para poder completarla\",\n  \"priority\": \"HIGH\",\n  \"assigneeId\": 1,\n  \"dueDate\": \"2099-12-31\"\n}",
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/postman/taskflow-api-v2.postman_collection.json" line=317>
    "description": "Crea una tarea bajo el proyecto 1. 201 + Location: /tasks/{id}. Nace en TODO. Lleva assigneeId para poder pasarla a DONE luego."
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/postman/taskflow-api-v2.postman_collection.json" line=401>
    "raw": "{\n  \"title\": \"Endpoint de login (revisado)\",\n  \"description\": \"POST /auth/login con JWT\",\n  \"priority\": \"HIGH\",\n  \"assigneeId\": 2,\n  \"dueDate\": \"2030-12-31\"\n}",
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/postman/taskflow-api-v2.postman_collection.json" line=452>
    "description": "Cambia el estado. Con assignee -> 200; a DONE sin assignee (prueba /tasks/6/status) -> 422."
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=1>
    # Especificación — `PATCH /tasks/{id}/assignee`
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=10>
    PATCH /tasks/4/assignee
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=14>
    { "assigneeId": 2 }
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=25>
    3. El cuerpo no trae `assigneeId`, lo trae en `null` o trae un número menor que 1 → **`400`** por
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=28>
    4. En cualquier otro caso: se asigna el responsable con `Task.setAssigneeId`, se guarda con el
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=34>
    - Comprobar que el usuario `assigneeId` existe. Exigiría inyectar `UserRepository` en `TaskService`,
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=36>
    - Quitar el responsable (`assigneeId: null`). Hoy es un 400 a propósito.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=41>
    `public record TaskAssigneeUpdateRequest(@NotNull @Positive Long assigneeId)`, con su Javadoc, en la
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=44>
    - Método nuevo en `TaskService`: `public Task reasignar(Task tarea, Long assigneeId)`. Recibe la
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=47>
    - Endpoint nuevo en `TaskController`: `@PatchMapping("/tasks/{id}/assignee")`, con
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=48>
    `@PathVariable("id") Long id` y `@Valid @RequestBody TaskAssigneeUpdateRequest request`.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=56>
    - tarea `TODO` sin responsable → se llama a `save` con la tarea ya con el `assigneeId` pedido
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=62>
    - `200` y `$.assigneeId` = el pedido;
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=74>
    | 1 | `PATCH /tasks/4/assignee` con `{"assigneeId": 2}` | `200`, `assigneeId` = 2 (la tarea 4 no tenía responsable) |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=75>
    | 2 | `GET /tasks/4` | `assigneeId` = 2: se guardó, no solo se respondió |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=77>
    | 4 | `PATCH /tasks/2/assignee` con `{"assigneeId": 3}` | `422` con `message` = `No se puede reasignar una tarea terminada.` (la 2 es `DONE`) |
</match>
```

[cost: 1% used · $0.30 left]
````

</details>


### `file_search`

**\*\*/Task\*.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/Task*.java"
}
```

</details>

<details>
<summary>22 lines</summary>

```
26 files found (showing first 20):
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/model/Task.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/model/TaskStatus.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/TaskController.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskResponse.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskRequest.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskStatusUpdateRequest.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/repository/TaskRepository.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/service/TaskService.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/service/TaskOrders.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/exception/TaskValidationException.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/exception/TaskStateException.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/exception/TaskNotFoundException.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/mapper/TaskMapper.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/TaskflowApiApplication.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/TaskRepositoryTest.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/TaskControllerTest.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/integration/TaskflowApiApplicationTests.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/integration/TaskRepositoryPostgresIT.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/unit/TaskValidationTest.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/unit/TaskServiceTest.java

[cost: 1% used · $0.30 left]
```

</details>


### `file_search`

**\*\*/Project\*.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/Project*.java"
}
```

</details>

<details>
<summary>16 lines</summary>

```
14 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/model/Project.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/ProjectController.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/ProjectRequest.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/ProjectResponse.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/ProjectSummaryResponse.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/repository/ProjectRepository.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/service/ProjectService.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/exception/ProjectNotFoundException.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/security/ProjectSecurity.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/mapper/ProjectMapper.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ProjectSummaryControllerTest.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ProjectControllerTest.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/integration/ProjectSummarySecurityTest.java
  /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/unit/ProjectSummaryServiceTest.java

[cost: 1% used · $0.30 left]
```

</details>


### `file_search`

**\*\*/assignee\*.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/assignee*.java"
}
```

</details>

```
No files found matching pattern: **/assignee*.java

[cost: 1% used · $0.30 left]
```


### `grep_search`

**Task|Project**

<details>
<summary>Arguments</summary>

```json
{
  "query": "Task|Project",
  "isRegexp": true
}
```

</details>

<details>
<summary>64 lines</summary>

````
3067 matches (more results are available)
```txt
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=1>
    # Arquitectura de TaskFlow
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=3>
    TaskFlow es una API REST con Spring Boot. La aplicación arranca en `TaskflowApiApplication` y organiza el código bajo `com.taskflow`: los controladores reciben HTTP, los servicios coordinan los casos de uso, los repositorios acceden a la base de datos y el modelo contiene las entidades y sus reglas.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=9>
    | `com.taskflow.controller` | Define las rutas HTTP y traduce entre peticiones y respuestas DTO. Por ejemplo, `TaskController` y `ProjectController`. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=10>
    | `com.taskflow.service` | Coordina los casos de uso y el acceso a repositorios. Incluye `TaskService`, `ProjectService` y `AuthService`. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=11>
    | `com.taskflow.repository` | Interfaces de Spring Data JPA para consultar y guardar entidades. `TaskRepository` y `ProjectRepository` heredan operaciones como `save` y `findById`. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=12>
    | `com.taskflow.model` | Entidades y conceptos del dominio: `Task`, `Project`, `User`, `TaskStatus`, `Priority` y `Role`. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=13>
    | `com.taskflow.dto` | Contratos de entrada y salida de la API. `TaskRequest` y `TaskResponse` separan el JSON de la entidad; los DTO de autenticación están en `com.taskflow.dto.auth`. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=14>
    | `com.taskflow.mapper` | Convierte DTOs en entidades y viceversa con mapeadores manuales, como `TaskMapper`. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=15>
    | `com.taskflow.security` | Autenticación JWT y autorización basada en datos: `JwtAuthenticationFilter`, `JwtService` y `ProjectSecurity`. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=16>
    | `com.taskflow.config` | Configura Spring Security y carga datos iniciales mediante `SecurityConfig` y `DataSeeder`. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=17>
    | `com.taskflow.advice` y `com.taskflow.exception` | Centraliza las respuestas de error con `GlobalExceptionHandler` y define excepciones del dominio y la aplicación. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=21>
    ## Recorrido de `POST /projects/{projectId}/tasks`
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=24>
    2. **Validación y entrada HTTP.** `TaskController.createTask` recibe `projectId` del path y un `TaskRequest` del JSON. `@Valid` aplica las restricciones de forma del DTO, como título no vacío y prioridad obligatoria.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=25>
    3. **Comprobación del proyecto.** El controlador consulta `ProjectService.buscarPorId(projectId)`. Si no existe, lanza `ProjectNotFoundException` y `GlobalExceptionHandler` devuelve 404.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=26>
    4. **Creación del dominio.** El controlador llama a `TaskService.crear`. El servicio usa `TaskMapper.aEntidadNueva`, que invoca `Task.crear` con los datos del DTO y el `projectId` de la ruta. El cliente no elige ni el estado ni el proyecto en el cuerpo.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=27>
    5. **Reglas y persistencia.** `Task.crear` construye la tarea en estado `TODO` y con id nulo. La entidad valida el título (de 3 a 120 caracteres), que exista un `projectId` y que la fecha límite no esté en el pasado. Si se incumple una regla, `TaskValidationException` se convierte en 400. Después, `TaskService` llama a `TaskRepository.save`; la implementación de Spring Data JPA persiste la entidad mediante Hibernate y la base de datos asigna el id.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=28>
    6. **Respuesta.** El controlador convierte la entidad guardada con `TaskMapper.aResponse` y responde 201 con el DTO y la cabecera `Location`, que apunta a `/tasks/{id}`.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=34>
    Las reglas propias de una tarea están junto a sus datos, en `Task` (`src/main/java/com/taskflow/model/Task.java`). `Task.crear` aplica las reglas de creación, incluida la fecha futura, y establece `TODO`; el constructor de rehidratación permite recuperar tareas cuya fecha ya pasó. `Task.setStatus` impide pasar a `DONE` sin responsable y `Task.estaVencida` calcula si una tarea está vencida.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=36>
    `TaskRequest` valida la forma de la entrada HTTP. `TaskService` coordina el caso de uso y traduce la excepción de `Task.setStatus` a `TaskStateException`, que `GlobalExceptionHandler` responde como 422. Los controladores comprueban condiciones de la ruta, como que el proyecto exista; no duplican las reglas del modelo. La autorización para borrar proyectos es una regla basada en datos: `ProjectSecurity` comprueba el dueño y `@PreAuthorize` permite borrar al dueño o a un administrador.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=40>
    `SecurityConfig` define una cadena sin estado (`STATELESS`). Las rutas de autenticación, `/info`, Swagger, la consola H2 y los archivos estáticos son públicos; el resto requiere autenticación. `POST /projects/{projectId}/tasks` está protegido por esta regla general.
</match>
```

[cost: 1% used · $0.30 left]
````

</details>


### `file_search`

**\*\*/\*assignee\***

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/*assignee*"
}
```

</details>

```
1 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/TaskAssigneeUpdateRequest.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/TaskAssigneeUpdateRequest.java"
}
```

</details>

```
No files found matching pattern: **/TaskAssigneeUpdateRequest.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/ReasignarTareaServiceTest.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/ReasignarTareaServiceTest.java"
}
```

</details>

```
No files found matching pattern: **/ReasignarTareaServiceTest.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/ReasignarTareaControllerTest.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/ReasignarTareaControllerTest.java"
}
```

</details>

```
No files found matching pattern: **/ReasignarTareaControllerTest.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/TaskAssigneeUpdateRequest\*.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/TaskAssigneeUpdateRequest*.java"
}
```

</details>

```
No files found matching pattern: **/TaskAssigneeUpdateRequest*.java

[cost: 1% used · $0.30 left]
```


### `grep_search`

**TaskAssigneeUpdateRequest**

<details>
<summary>Arguments</summary>

```json
{
  "query": "TaskAssigneeUpdateRequest",
  "isRegexp": false
}
```

</details>

<details>
<summary>13 lines</summary>

````
3 matches
```txt
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=41>
    `public record TaskAssigneeUpdateRequest(@NotNull @Positive Long assigneeId)`, con su Javadoc, en la
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=48>
    `@PathVariable("id") Long id` y `@Valid @RequestBody TaskAssigneeUpdateRequest request`.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=86>
    - No toques archivos fuera de `TaskAssigneeUpdateRequest.java` (nuevo), `TaskService.java`,
</match>
```

[cost: 1% used · $0.30 left]
````

</details>


### `grep_search`

**reasignar**

<details>
<summary>Arguments</summary>

```json
{
  "query": "reasignar",
  "isRegexp": false
}
```

</details>

<details>
<summary>25 lines</summary>

````
7 matches
```txt
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=23>
    `No se puede reasignar una tarea terminada.`. Se lanza `TaskStateException`, la misma que usa
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=44>
    - Método nuevo en `TaskService`: `public Task reasignar(Task tarea, Long assigneeId)`. Recibe la
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=54>
    - **Unit** `src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java`, con
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=59>
    - **Slice** `src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java`, con
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=63>
    - `422` cuando `reasignar` lanza `TaskStateException`;
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=65>
    - `400` con el cuerpo `{}`, y `reasignar` **nunca** se llama (`verify(taskService, never())`).
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=77>
    | 4 | `PATCH /tasks/2/assignee` con `{"assigneeId": 3}` | `422` con `message` = `No se puede reasignar una tarea terminada.` (la 2 es `DONE`) |
</match>
```

[cost: 1% used · $0.30 left]
````

</details>


### `grep_search`

**PATCH /tasks/{id}/assignee**

<details>
<summary>Arguments</summary>

```json
{
  "query": "PATCH /tasks/{id}/assignee",
  "isRegexp": false
}
```

</details>

<details>
<summary>7 lines</summary>

````
1 matches
```txt
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=1>
    # Especificación — `PATCH /tasks/{id}/assignee`
</match>
```

[cost: 1% used · $0.30 left]
````

</details>


### `grep_search`

**TaskController**

<details>
<summary>Arguments</summary>

```json
{
  "query": "TaskController",
  "isRegexp": false
}
```

</details>

<details>
<summary>64 lines</summary>

````
46 matches (more results are available)
```txt
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=47>
    - Endpoint nuevo en `TaskController`: `@PatchMapping("/tasks/{id}/assignee")`, con
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=60>
    `@WebMvcTest(TaskController.class)`, `@AutoConfigureMockMvc(addFilters = false)` y `@MockitoBean`
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md" line=87>
    `TaskController.java` y las dos clases de test nuevas.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/overdue.md" line=21>
    - Endpoint nuevo en `TaskController`: `@GetMapping("/tasks/overdue")`. Spring la elige antes que `GET /tasks/{id}` sin importar el orden de declaración: no escribas comentarios sobre ese orden (hoy `GET /tasks/overdue` responde `400` con «El
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/overdue.md" line=28>
    - Slice en `TaskControllerTest`: `GET /tasks/overdue` responde `200` y el JSON trae el id y el title de las tareas que devuelve el servicio (el orden se prueba en el unit).
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/overdue.md" line=39>
    - No toques archivos fuera de `TaskService.java`, `TaskController.java`, `TaskServiceTest.java` y
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/overdue.md" line=40>
    `TaskControllerTest.java`.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/unassigned.md" line=22>
    - Endpoint nuevo en `TaskController`: `@GetMapping("/tasks/unassigned")`, junto a `GET /tasks/overdue`.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/unassigned.md" line=35>
    - Slice en `TaskControllerTest`: `GET /tasks/unassigned` responde `200` y el JSON trae el `id` y el
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/unassigned.md" line=47>
    - No toques archivos fuera de `TaskService.java`, `TaskController.java`, `TaskServiceTest.java` y
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/specs/unassigned.md" line=48>
    `TaskControllerTest.java`.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=9>
    | `com.taskflow.controller` | Define las rutas HTTP y traduce entre peticiones y respuestas DTO. Por ejemplo, `TaskController` y `ProjectController`. |
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=24>
    2. **Validación y entrada HTTP.** `TaskController.createTask` recibe `projectId` del path y un `TaskRequest` del JSON. `@Valid` aplica las restricciones de forma del DTO, como título no vacío y prioridad obligatoria.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/docs/ARQUITECTURA.md" line=51>
    - **Slices (`slice`).** `TaskControllerTest` y `ProjectControllerTest` usan `@WebMvcTest` para probar HTTP, validación y errores con servicios simulados. Desactivan los filtros para aislar la capa web; la seguridad real se prueba en integración. `TaskRepositoryTest` usa `@DataJpaTest` y una base H2 aislada para probar persistencia y consultas.
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/.github/skills/crear-endpoint-taskflow/SKILL.md" line=18>
    - el controller donde va a vivir la ruta: `ProjectController` para `/projects/...`, `TaskController`
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/.github/skills/crear-endpoint-taskflow/SKILL.md" line=40>
    `TaskControllerTest`) no las conoce: fallaría al levantar el contexto y la única salida sería
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/evidencia/dia4/tester-sesion.md" line=578>
    slice/TaskControllerTest.java (3 match(es)):
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/evidencia/dia4/tester-sesion.md" line=579>
    43:  * TaskControllerTest — SLICE web. El CRUD no necesita un @SpringBootTest lento: le basta
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/evidencia/dia2/checklist-overdue.txt" line=2>
    .../com/taskflow/controller/TaskController.java    |  8 +++++
</match>
<match path="/home/bruno/academia/taskflow-copilot-brunoanc/evidencia/dia2/checklist-overdue.txt" line=4>
    .../com/taskflow/slice/TaskControllerTest.java     | 25 +++++++++++++
</match>
```

[cost: 1% used · $0.30 left]
````

</details>


### `file_search`

**\*\*/TaskController.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/TaskController.java"
}
```

</details>

```
1 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/TaskController.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/TaskService.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/TaskService.java"
}
```

</details>

```
1 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/service/TaskService.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/TaskMapper.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/TaskMapper.java"
}
```

</details>

```
1 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/mapper/TaskMapper.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/TaskRepository.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/TaskRepository.java"
}
```

</details>

```
1 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/repository/TaskRepository.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/Task.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/Task.java"
}
```

</details>

```
1 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/model/Task.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/TaskRequest.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/TaskRequest.java"
}
```

</details>

```
1 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskRequest.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/TaskResponse.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/TaskResponse.java"
}
```

</details>

```
1 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskResponse.java

[cost: 1% used · $0.30 left]
```


### `file_search`

**\*\*/\*Tarea\*.java**

<details>
<summary>Arguments</summary>

```json
{
  "query": "**/*Tarea*.java"
}
```

</details>

```
2 files found:
  /home/bruno/academia/taskflow-copilot-brunoanc/taskflow-mcp/src/main/java/com/taskflow/mcp/Tarea.java
  /home/bruno/academia/taskflow-copilot-brunoanc/taskflow-mcp/src/main/java/com/taskflow/mcp/NuevaTarea.java

[cost: 1% used · $0.30 left]
```


### Copilot

\<final_answer>
/home/bruno/academia/taskflow-copilot-brunoanc/specs/assignee.md:1-93
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/TaskController.java:1-200
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/service/TaskService.java:1-200
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/model/Task.java:1-200
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskRequest.java:1-200
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskResponse.java:1-200
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/mapper/TaskMapper.java:1-200
/home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/repository/TaskRepository.java:1-200
/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java:1-200
/home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java:1-200
\</final_answer>


---

<sub>9s</sub>

### `bash`

**Comprueba cambios previos del árbol de trabajo**

`$ git status --short`

```

<shellId: 0 completed with exit code 0>

[cost: 1% used · $0.30 left]
```


---

<sub>25s</sub>

### `bash`

**Lee service, modelo, validación y pruebas vecinas**

`$ sed -n '1,240p' src/main/java/com/taskflow/service/TaskService.java && printf '\n--- Task model ---\n' && sed -n '1,230p' src/main/java/com/taskflow/model/Task.java && printf '\n--- Status DTO ---\n' && cat src/main/java/com/taskflow/dto/TaskStatusUpdateRequest.java && printf '\n--- State exception ---\n' && cat src/main/java/com/taskflow/exception/TaskStateException.java && printf '\n--- Existing target test files ---\n' && for f in src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java; do if test -f "$f"; then printf '\n### %s\n' "$f"; sed -n '1,240p' "$f"; fi; done`

<details>
<summary>366 lines</summary>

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

--- Task model ---
package com.taskflow.model;

import com.taskflow.exception.TaskValidationException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Task — entidad central del dominio TaskFlow (persistida con JPA).
 *
 * Es una clase de dominio normal (8 campos, validaciones, comportamiento): NO hay un "modelo de
 * BD" aparte. Lo que la hace entidad, todo por anotación:
 *   - @Entity + @Table(name = "tasks"): esta clase mapea a la tabla TASKS.
 *   - @Id + @GeneratedValue(IDENTITY): el id lo asigna la BD (columna autoincremental). Nada de
 *     secuencia manual en Java: el id lo pone la BD y nadie más.
 *   - @Enumerated(STRING) en status y priority: se guardan como TEXTO ('TODO'), NUNCA como ORDINAL
 *     (0,1,2): reordenar o insertar un enum corrompería datos históricos. El orden LOW,MED,HIGH
 *     es contrato del SORT (compareTo), no del almacenamiento.
 *   - relación @ManyToOne Task->Project (patrón "asociación de solo lectura"): la COLUMNA la
 *     manda el escalar 'projectId' (por eso Task.crear, TaskService, mappers y DTOs hablan de projectId);
 *     el objeto 'project' solo NAVEGA. Frase ancla: "la columna manda; el objeto navega".
 *
 * Tensión JPA vs validaciones: JPA rehidrata
 * por reflexión con un constructor sin args protegido, SIN pasar por las validaciones. Está bien:
 * Task.crear(...) sigue siendo el ÚNICO camino de CREACIÓN de negocio; JPA solo REHIDRATA datos que
 * ya existían (la distinción crear/rehidratar).
 *
 * OJO: las columnas persistentes NO pueden ser 'final' (JPA las escribe por reflexión tras el no-arg);
 * por eso title/description/projectId/dueDate no son 'final'. La inmutabilidad
 * de negocio la sigue garantizando la ausencia de setters públicos para esos campos.
 */
@Entity
@Table(name = "tasks")
public class Task implements Comparable<Task> {

    // Reglas de longitud del título (regla de negocio).
    private static final int TITULO_MIN = 3;
    private static final int TITULO_MAX = 120;

    // id nace null; lo asigna la BD (IDENTITY). Ver setId (uso interno de JPA/repo).
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String title;

    private String description;                 // por convención -> columna DESCRIPTION

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status;                  // texto 'TODO'/'IN_PROGRESS'/'DONE' (nunca 0/1/2)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority;                  // texto 'LOW'/'MED'/'HIGH'

    // La COLUMNA project_id la posee este escalar (insertable/updatable por default). Sigue siendo
    // el dueño: Task.crear, el mapper y el servicio hablan con projectId, no con el objeto.
    @Column(name = "project_id", nullable = false)
    private Long projectId;

    // assigneeId se queda Long a secas (juicio explícito): es nullable, NUNCA navegamos al User
    // completo al leer tareas, y las derived queries operan igual. No toda FK necesita ser objeto:
    // mapea objeto cuando NAVEGAS, deja el id cuando solo REFERENCIAS.
    @Column(name = "assignee_id")
    private Long assigneeId;

    private LocalDate dueDate;                  // por convención -> columna DUE_DATE (camelCase->snake_case)

    /**
     * Asociación de SOLO LECTURA hacia el proyecto. Comparte la MISMA columna project_id con
     * el escalar de arriba, pero marcada insertable=false/updatable=false: no escribe la columna (el
     * escalar lo hace), solo permite NAVEGAR (task.getProject().getName()). LAZY: no se carga hasta
     * que se toca — y fuera de una sesión abierta, tocarla lanza LazyInitializationException (por eso
     * la API responde con DTOs, nunca con la entidad).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", insertable = false, updatable = false)
    private Project project;

    /**
     * Constructor NO-ARG protegido: EXCLUSIVO de JPA (rehidratación por reflexión). Nunca es un camino
     * de creación de negocio. Su existencia es obligatoria para cualquier @Entity: sin él, al arrancar
     * Hibernate lanza "No default constructor for entity: com.taskflow.model.Task".
     */
    protected Task() {
        // solo para JPA: rehidratación, nunca creación de negocio
    }

    /**
     * Constructor de REHIDRATACIÓN: reconstruye una tarea que YA existía (semilla del DataSeeder,
     * datos releídos). Valida las INVARIANTES que siempre deben cumplirse (título y proyecto), pero
     * NO la regla temporal de dueDate: una tarea vencida es un dato válido que hay que poder releer.
     */
    public Task(Long id, String title, String description, TaskStatus status,
                Priority priority, Long projectId, Long assigneeId, LocalDate dueDate)
            throws TaskValidationException {
        // Invariante 1: título obligatorio, 3-120 chars.
        if (title == null || title.isBlank()) {
            throw new TaskValidationException("El título es obligatorio (no puede ir vacío).");
        }
        if (title.length() < TITULO_MIN || title.length() > TITULO_MAX) {
            throw new TaskValidationException(
                    "El título debe tener entre " + TITULO_MIN + " y " + TITULO_MAX
                            + " caracteres; recibí " + title.length() + ": \"" + title + "\".");
        }
        // Invariante 2: una tarea no puede existir sin proyecto (regla de negocio).
        if (projectId == null) {
            throw new TaskValidationException(
                    "Una tarea no puede existir sin proyecto (projectId == null).");
        }
        this.id = id;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.projectId = projectId;
        this.assigneeId = assigneeId;
        this.dueDate = dueDate;
    }

    /**
     * Factory de CREACIÓN de negocio: añade la regla temporal (dueDate no en el pasado) y delega en
     * el constructor. id nace null, status nace TODO. La usan el mapper y el servicio tal cual: que
     * Task sea @Entity no cambia esta firma.
     */
    public static Task crear(String title, String description, Priority priority,
                             LocalDate dueDate, Long projectId, Long assigneeId)
            throws TaskValidationException {
        if (dueDate != null && dueDate.isBefore(LocalDate.now())) {
            throw new TaskValidationException(
                    "La fecha límite no puede estar en el pasado: " + dueDate + ".");
        }
        return new Task(null, title, description, TaskStatus.TODO, priority, projectId, assigneeId, dueDate);
    }

    // ---- Comportamiento: vive CON los datos ----

    /** true si tiene fecha, ya pasó, y la tarea aún no está terminada. */
    public boolean estaVencida() {
        return dueDate != null && dueDate.isBefore(LocalDate.now()) && status != TaskStatus.DONE;
    }

    // ---- Getters ----

    public Long getId() {
        return id;
    }

    /** Uso interno (JPA/repo) para el id autoincremental. Nadie más lo llama a mano. */
    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public Priority getPriority() {
        return priority;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getAssigneeId() {
        return assigneeId;
    }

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

--- Status DTO ---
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

--- State exception ---
package com.taskflow.exception;

/**
 * TaskStateException — el request está BIEN FORMADO, pero el ESTADO del dominio no permite la
 * operación. El GlobalExceptionHandler la mapea a 422 Unprocessable Entity.
 *
 * Por qué existe (decisión de diseño, 422 vs 400): "pasar a DONE una tarea sin
 * responsable" no es un error de FORMATO (eso sería 400) ni de "recurso inexistente" (404): el JSON
 * es impecable, pero la regla de negocio dice "todavía no". 422 comunica exactamente eso: "no
 * reintentes igual — primero asigna a alguien".
 *
 * Es UNCHECKED (extiende RuntimeException): sube sola hasta el advice sin ensuciar las firmas. La
 * regla de negocio sigue viviendo en Task.setStatus (que lanza la CHECKED TaskValidationException);
 * TaskService.cambiarStatus la CAPTURA y la TRADUCE a esta excepción. Así TaskValidationException
 * conserva su significado (400 en creación/edición) y el 422 queda reservado a la regla de estado.
 */
public class TaskStateException extends RuntimeException {

    public TaskStateException(String mensaje) {
        super(mensaje);
    }
}

--- Existing target test files ---
<shellId: 1 completed with exit code 0>

[cost: 2% used · $0.30 left]
```

</details>


---

<sub>29s</sub>

### `bash`

**Confirma DTO y patrones existentes de pruebas**

`$ cat src/main/java/com/taskflow/dto/TaskResponse.java && printf '\n--- TaskMapper ---\n' && sed -n '1,180p' src/main/java/com/taskflow/mapper/TaskMapper.java && printf '\n--- Slice test conventions ---\n' && sed -n '1,240p' src/test/java/com/taskflow/slice/TaskControllerTest.java && printf '\n--- Task service test conventions ---\n' && sed -n '1,200p' src/test/java/com/taskflow/unit/TaskServiceTest.java`

<details>
<summary>16 lines</summary>

```
Output too large to read at once (22.3 KB). Saved to: /tmp/1796667205666-copilot-tool-output-105936-5f6e1f46-3b3f-44d9-a4df-d65c4d222958.txt
Consider using tools like rg (for searching), head/tail (for viewing start/end), view with view_range (for specific sections), or jq (for JSON) to examine portions of the output.

Preview (first 500 chars):
package com.taskflow.dto;

import com.taskflow.model.Priority;
import com.taskflow.model.TaskStatus;

import java.time.LocalDate;

/**
 * TaskResponse — el CONTRATO de SALIDA de una tarea (lo que la API devuelve). Es un record: Jackson
 * lo serializa a JSON por sus componentes.
 *
 * "¿Si trae los mismos 8 campos que la entidad, para qué el DTO?" — son casi iguales; el valor
 * es el DESACOPLE. La entidad Task lleva anotaciones JPA (@Entity/@Id...) que NO tienen por qué
 * asomar en el JSON, y 
<shellId: 2 completed with exit code 0>

[cost: 2% used · $0.29 left]
```

</details>


---

<sub>31s</sub>

### `bash`

**Extrae los patrones mínimos para construir los tests**

`$ sed -n '1,100p' src/main/java/com/taskflow/dto/TaskResponse.java; printf '\n--- Slice setup/mocks ---\n'; sed -n '1,100p' src/test/java/com/taskflow/slice/TaskControllerTest.java; printf '\n--- Test utilities/tasks ---\n'; sed -n '1,100p' src/test/java/com/taskflow/unit/TaskServiceTest.java`

<details>
<summary>200 lines</summary>

```
package com.taskflow.dto;

import com.taskflow.model.Priority;
import com.taskflow.model.TaskStatus;

import java.time.LocalDate;

/**
 * TaskResponse — el CONTRATO de SALIDA de una tarea (lo que la API devuelve). Es un record: Jackson
 * lo serializa a JSON por sus componentes.
 *
 * "¿Si trae los mismos 8 campos que la entidad, para qué el DTO?" — son casi iguales; el valor
 * es el DESACOPLE. La entidad Task lleva anotaciones JPA (@Entity/@Id...) que NO tienen por qué
 * asomar en el JSON, y hay entidades con campos que JAMÁS deben salir (el passwordHash de User). El
 * contrato de salida se mantiene estable aunque la entidad cambie por dentro.
 */
public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskStatus status,
        Priority priority,
        Long projectId,
        Long assigneeId,
        LocalDate dueDate
) {
}

--- Slice setup/mocks ---
package com.taskflow.slice;

import com.taskflow.controller.TaskController;
import com.taskflow.exception.TaskNotFoundException;
import com.taskflow.exception.TaskStateException;
import com.taskflow.exception.TaskValidationException;
import com.taskflow.model.Priority;
import com.taskflow.model.Project;
import com.taskflow.model.Task;
import com.taskflow.model.TaskStatus;
import com.taskflow.security.JwtAuthenticationFilter;
import com.taskflow.service.ProjectService;
import com.taskflow.service.TaskService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TaskControllerTest — SLICE web. El CRUD no necesita un @SpringBootTest lento: le basta
 * @WebMvcTest. Aquí NO se levanta JPA, ni el seeder, ni la seguridad real: solo la
 * capa web (controller + advice + Jackson + validación). El service es un @MockitoBean.
 *
 * Las 3 anotaciones CLAVE del slice:
 *   1. @WebMvcTest(TaskController.class) -> levanta SOLO la capa web de este controller.
 *   2. @MockitoBean del/los service(s) -> el colaborador ausente, programado con when(...).
 *   3. @AutoConfigureMockMvc(addFilters = false) -> la seguridad NO se prueba en el slice: se prueba
 *      donde vive, en integration/. Sin esto, el slice aplica la seguridad default de Boot y TODO da 401.
 *
 * Tropiezo típico: el slice ESCANEA los Filter @Component, y JwtAuthenticationFilter arrastra
 * JwtService/JpaUserDetailsService al contexto -> "No qualifying bean of type 'JwtService'". Solución:
 * @MockitoBean JwtAuthenticationFilter (se mockea el filtro para que el slice no cargue sus dependencias).
 *
 * @Mock vs @MockitoBean: aquí HAY contexto Spring -> @MockitoBean (sustituye un bean). En
 * unit/ NO hay Spring -> @Mock. Regla mecánica: ¿la clase tiene una anotación @...Test de Spring? -> bean.
 *
 * Aquí no hay token: ningún filtro lo exige (addFilters = false).
 */
@WebMvcTest(TaskController.class)
@AutoConfigureMockMvc(addFilters = false)
class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TaskService taskService;

    @MockitoBean
    private ProjectService projectService;   // TaskController también inyecta ProjectService (cableo Task<->Project)

    // Sin esto: el slice intenta construir el Filter @Component real -> No qualifying bean 'JwtService'.
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    // ==================== GET (contra el stub del service, no una semilla) ====================

    @Test
    void getTasks_sinFiltro_retorna200YLista() throws Exception {
        when(taskService.listar()).thenReturn(List.of(
                tarea(1L, "Primera", TaskStatus.TODO),
                tarea(2L, "Segunda", TaskStatus.IN_PROGRESS)));

        mockMvc.perform(get("/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Primera"));
    }

    // ==================== Listado de vencidas ====================
    // La lista la fija el mock: aquí se prueba que la RUTA llega al método nuevo (200, no el 400 de
    // /tasks/{id}) y que el JSON trae los campos del TaskResponse. El orden se prueba en TaskServiceTest.

    @Test
    void getOverdue_retorna200ConLasTareasDelServicio() throws Exception {
        when(taskService.vencidas()).thenReturn(List.of(
                tareaConFecha(7L, "Corregir bug de fechas", 2L, LocalDate.now().minusDays(1))));

--- Test utilities/tasks ---
package com.taskflow.unit;

import com.taskflow.dto.TaskRequest;
import com.taskflow.exception.TaskNotFoundException;
import com.taskflow.exception.TaskStateException;
import com.taskflow.exception.TaskValidationException;
import com.taskflow.model.Priority;
import com.taskflow.model.Task;
import com.taskflow.model.TaskStatus;
import com.taskflow.repository.TaskRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TaskServiceTest — UNIT PURO con Mockito: aquí NO arranca Spring — la clase corre en MILISEGUNDOS.
 *
 * Por qué Mockito: TaskRepository es una interfaz cuya única implementación es un proxy de Spring Data
 * respaldado por una BD. Un *fake* en memoria (rápido y determinista) también sería legítimo, pero no
 * existe: para probar el service EN AISLAMIENTO no hay implementación de juguete que instanciar
 * -> por eso existe Mockito: el mock SUSTITUYE al fake cuando el colaborador real exige infraestructura.
 *
 * Reglas aplicadas:
 *   - @ExtendWith(MockitoExtension.class): sin ella, @Mock queda null.
 *   - Los DATOS (Task) se construyen DE VERDAD con el constructor de rehidratación; SOLO el COLABORADOR
 *     (el repository) se mockea.
 *   - MockitoExtension corre en strict-stubs: un when(...) que ningún camino usa FALLA la clase
 *     (UnnecessaryStubbingException) -> aquí cada stub tiene propósito.
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository repository;

    @InjectMocks
    private com.taskflow.service.TaskService service;

    private static final Long PROYECTO = 1L;

    @Nested
    @DisplayName("crear")
    class Crear {

        @Test
        void crear_valida_delegaEnSaveYDevuelveTareaConId() throws TaskValidationException {
            // El request pasa por TaskMapper.aEntidadNueva -> Task.crear (status=TODO, id=null). El
            // repositorio, mockeado, "devuelve" una tarea YA con id (lo que la BD real haría en save).
            TaskRequest request = new TaskRequest("Redactar informe", "desc", Priority.HIGH, 5L, null);
            Task tareaConId = new Task(99L, "Redactar informe", "desc",
                    TaskStatus.TODO, Priority.HIGH, PROYECTO, 5L, null);
            when(repository.save(any(Task.class))).thenReturn(tareaConId);

            Task creada = service.crear(request, PROYECTO);

            assertNotNull(creada.getId());
            assertEquals(99L, creada.getId());
        }

        @Test
        @DisplayName("thenThrow: el mock simula una BD caída — lo que el colaborador real no te da nunca")
        void crear_conBdCaida_propagaLaExcepcion() {
            // thenThrow: con la BD real NO puedes provocar una caída a demanda; el mock sí.
            TaskRequest request = new TaskRequest("Tarea válida", "desc", Priority.MED, 5L, null);
            when(repository.save(any(Task.class)))
                    .thenThrow(new RuntimeException("Conexión a la BD perdida"));

            assertThrows(RuntimeException.class, () -> service.crear(request, PROYECTO));
        }
    }

    @Nested
    @DisplayName("cambiarStatus")
    class CambiarStatus {

        @Test
        void cambiarStatus_conAssignee_guardaDone() {
            // El dato se construye REAL (constructor de rehidratación), con assignee -> SÍ puede pasar a
            // DONE. Solo el repository (colaborador) se mockea.
            Task tareaConAssignee = tarea(1L, "Con responsable", 5L);
            when(repository.findById(1L)).thenReturn(Optional.of(tareaConAssignee));
            when(repository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
<shellId: 3 completed with exit code 0>

[cost: 2% used · $0.29 left]
```

</details>


---

<sub>46s</sub>

### Copilot

La ruta encaja en el `TaskService` actual sin añadir dependencias. Añadiré el DTO validado, la operación de reasignación y las dos pruebas nuevas requeridas.

---

<sub>46s</sub>

### `apply_patch`

<details>
<summary>Arguments</summary>

```json
"*** Begin Patch\n*** Add File: src/main/java/com/taskflow/dto/TaskAssigneeUpdateRequest.java\n+package com.taskflow.dto;\n+\n+import jakarta.validation.constraints.NotNull;\n+import jakarta.validation.constraints.Positive;\n+\n+/**\n+ * TaskAssigneeUpdateRequest — cuerpo del PATCH /tasks/{id}/assignee.\n+ * Solo permite actualizar el identificador del responsable.\n+ */\n+public record TaskAssigneeUpdateRequest(\n+\n+        @NotNull(message = \"El responsable es obligatorio.\")\n+        @Positive(message = \"El identificador del responsable debe ser positivo.\")\n+        Long assigneeId\n+) {\n+}\n*** Update File: src/main/java/com/taskflow/service/TaskService.java\n@@\n     public Task cambiarStatus(Long id, TaskStatus nuevoStatus) {\n         Task task = repository.findById(id)\n                 .orElseThrow(() -> new TaskNotFoundException(id));\n         try {\n             task.setStatus(nuevoStatus);\n@@\n         return repository.save(task);\n     }\n \n+    /**\n+     * Cambia el responsable de una tarea existente. Una tarea terminada conserva a quien la terminó.\n+     */\n+    public Task reasignar(Task tarea, Long assigneeId) {\n+        if (tarea.getStatus() == TaskStatus.DONE) {\n+            throw new TaskStateException(\"No se puede reasignar una tarea terminada.\");\n+        }\n+        tarea.setAssigneeId(assigneeId);\n+        return repository.save(tarea);\n+    }\n+\n     /**\n      * Completa una tarea (la pasa a DONE). DELEGA en cambiarStatus(id, DONE): un\n      * solo camino para \"cambiar de estado\", que además hereda la traducción a 422.\n      */\n*** Update File: src/main/java/com/taskflow/controller/TaskController.java\n@@\n import com.taskflow.dto.TaskRequest;\n import com.taskflow.dto.TaskResponse;\n+import com.taskflow.dto.TaskAssigneeUpdateRequest;\n import com.taskflow.dto.TaskStatusUpdateRequest;\n@@\n     public TaskResponse patchStatus(@PathVariable(\"id\") Long id,\n                                     @Valid @RequestBody TaskStatusUpdateRequest request) {\n         Task actualizada = taskService.cambiarStatus(id, request.status());\n         return TaskMapper.aResponse(actualizada);\n     }\n+\n+    /** PATCH /tasks/{id}/assignee — cambia solo el responsable; 404 si la tarea no existe. */\n+    @Operation(summary = \"Cambia el responsable de una tarea\",\n+            description = \"Actualiza solo el responsable. Una tarea terminada no se puede reasignar.\")\n+    @PatchMapping(\"/tasks/{id}/assignee\")\n+    public TaskResponse patchAssignee(@PathVariable(\"id\") Long id,\n+                                      @Valid @RequestBody TaskAssigneeUpdateRequest request) {\n+        Task tarea = taskService.buscarPorId(id)\n+                .orElseThrow(() -> new TaskNotFoundException(id));\n+        Task actualizada = taskService.reasignar(tarea, request.assigneeId());\n+        return TaskMapper.aResponse(actualizada);\n+    }\n }\n*** Add File: src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java\n+package com.taskflow.unit;\n+\n+import com.taskflow.exception.TaskStateException;\n+import com.taskflow.exception.TaskValidationException;\n+import com.taskflow.model.Priority;\n+import com.taskflow.model.Task;\n+import com.taskflow.model.TaskStatus;\n+import com.taskflow.repository.TaskRepository;\n+import com.taskflow.service.TaskService;\n+import org.junit.jupiter.api.Test;\n+import org.junit.jupiter.api.extension.ExtendWith;\n+import org.mockito.ArgumentCaptor;\n+import org.mockito.InjectMocks;\n+import org.mockito.Mock;\n+import org.mockito.junit.jupiter.MockitoExtension;\n+\n+import static org.junit.jupiter.api.Assertions.assertEquals;\n+import static org.junit.jupiter.api.Assertions.assertSame;\n+import static org.junit.jupiter.api.Assertions.assertThrows;\n+import static org.mockito.Mockito.never;\n+import static org.mockito.Mockito.verify;\n+\n+/** Unit de TaskService.reasignar: repositorio mockeado y entidades reales. */\n+@ExtendWith(MockitoExtension.class)\n+class ReasignarTareaServiceTest {\n+\n+    @Mock\n+    private TaskRepository repository;\n+\n+    @InjectMocks\n+    private TaskService service;\n+\n+    @Test\n+    void reasignar_tareaPendiente_guardaElNuevoResponsable() throws TaskValidationException {\n+        Task tarea = new Task(1L, \"Tarea pendiente\", \"Descripción\", TaskStatus.TODO,\n+                Priority.MED, 1L, null, null);\n+\n+        service.reasignar(tarea, 2L);\n+\n+        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);\n+        verify(repository).save(captor.capture());\n+        assertSame(tarea, captor.getValue());\n+        assertEquals(2L, captor.getValue().getAssigneeId());\n+    }\n+\n+    @Test\n+    void reasignar_tareaTerminada_lanzaExcepcionYSinGuardar() throws TaskValidationException {\n+        Task tarea = new Task(1L, \"Tarea terminada\", \"Descripción\", TaskStatus.DONE,\n+                Priority.MED, 1L, 3L, null);\n+\n+        TaskStateException exception = assertThrows(TaskStateException.class,\n+                () -> service.reasignar(tarea, 2L));\n+\n+        assertEquals(\"No se puede reasignar una tarea terminada.\", exception.getMessage());\n+        verify(repository, never()).save(tarea);\n+    }\n+}\n*** Add File: src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java\n+package com.taskflow.slice;\n+\n+import com.taskflow.exception.TaskStateException;\n+import com.taskflow.model.Priority;\n+import com.taskflow.model.Task;\n+import com.taskflow.model.TaskStatus;\n+import com.taskflow.security.JwtAuthenticationFilter;\n+import com.taskflow.service.ProjectService;\n+import com.taskflow.service.TaskService;\n+import org.junit.jupiter.api.Test;\n+import org.springframework.beans.factory.annotation.Autowired;\n+import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;\n+import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;\n+import org.springframework.http.MediaType;\n+import org.springframework.test.context.bean.override.mockito.MockitoBean;\n+import org.springframework.test.web.servlet.MockMvc;\n+\n+import java.util.Optional;\n+\n+import static org.mockito.ArgumentMatchers.any;\n+import static org.mockito.ArgumentMatchers.eq;\n+import static org.mockito.Mockito.doThrow;\n+import static org.mockito.Mockito.never;\n+import static org.mockito.Mockito.verify;\n+import static org.mockito.Mockito.when;\n+import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;\n+import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;\n+import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;\n+\n+/** Slice web de PATCH /tasks/{id}/assignee. */\n+@WebMvcTest(com.taskflow.controller.TaskController.class)\n+@AutoConfigureMockMvc(addFilters = false)\n+class ReasignarTareaControllerTest {\n+\n+    @Autowired\n+    private MockMvc mockMvc;\n+\n+    @MockitoBean\n+    private TaskService taskService;\n+\n+    @MockitoBean\n+    private ProjectService projectService;\n+\n+    @MockitoBean\n+    private JwtAuthenticationFilter jwtAuthenticationFilter;\n+\n+    @Test\n+    void patchAssignee_tareaExistente_devuelve200ConResponsable() throws Exception {\n+        Task tarea = tarea(4L, TaskStatus.TODO, 2L);\n+        when(taskService.buscarPorId(4L)).thenReturn(Optional.of(tarea));\n+        when(taskService.reasignar(tarea, 2L)).thenReturn(tarea);\n+\n+        mockMvc.perform(patch(\"/tasks/4/assignee\")\n+                        .contentType(MediaType.APPLICATION_JSON)\n+                        .content(\"{\\\"assigneeId\\\":2}\"))\n+                .andExpect(status().isOk())\n+                .andExpect(jsonPath(\"$.assigneeId\").value(2));\n+    }\n+\n+    @Test\n+    void patchAssignee_tareaTerminada_devuelve422() throws Exception {\n+        Task tarea = tarea(4L, TaskStatus.DONE, 3L);\n+        when(taskService.buscarPorId(4L)).thenReturn(Optional.of(tarea));\n+        doThrow(new TaskStateException(\"No se puede reasignar una tarea terminada.\"))\n+                .when(taskService).reasignar(tarea, 2L);\n+\n+        mockMvc.perform(patch(\"/tasks/4/assignee\")\n+                        .contentType(MediaType.APPLICATION_JSON)\n+                        .content(\"{\\\"assigneeId\\\":2}\"))\n+                .andExpect(status().isUnprocessableEntity())\n+                .andExpect(jsonPath(\"$.message\").value(\"No se puede reasignar una tarea terminada.\"));\n+    }\n+\n+    @Test\n+    void patchAssignee_tareaInexistente_devuelve404() throws Exception {\n+        when(taskService.buscarPorId(99L)).thenReturn(Optional.empty());\n+\n+        mockMvc.perform(patch(\"/tasks/99/assignee\")\n+                        .contentType(MediaType.APPLICATION_JSON)\n+                        .content(\"{\\\"assigneeId\\\":2}\"))\n+                .andExpect(status().isNotFound());\n+    }\n+\n+    @Test\n+    void patchAssignee_sinAssigneeId_devuelve400YSinReasignar() throws Exception {\n+        mockMvc.perform(patch(\"/tasks/6/assignee\")\n+                        .contentType(MediaType.APPLICATION_JSON)\n+                        .content(\"{}\"))\n+                .andExpect(status().isBadRequest())\n+                .andExpect(jsonPath(\"$.errors.assigneeId\").exists());\n+\n+        verify(taskService, never()).reasignar(any(Task.class), eq(2L));\n+    }\n+\n+    private Task tarea(Long id, TaskStatus status, Long assigneeId) throws Exception {\n+        return new Task(id, \"Tarea de prueba\", \"Descripción\", status,\n+                Priority.MED, 1L, assigneeId, null);\n+    }\n+}\n*** End Patch\n"
```

</details>

```
Added 3 file(s): /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/dto/TaskAssigneeUpdateRequest.java, /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java, /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java
Modified 2 file(s): /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/service/TaskService.java, /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/TaskController.java

[cost: 3% used · $0.29 left]
```


---

<sub>1m 7s</sub>

### `bash`

**Ejecuta la suite Maven completa solicitada**

`$ mvn -q test`

<details>
<summary>7 lines</summary>

```
Output too large to read at once (34.1 KB). Saved to: /tmp/1796667240205-copilot-tool-output-105936-af98f495-fab9-4d7f-b12d-2508ef36210d.txt
Consider using tools like rg (for searching), head/tail (for viewing start/end), view with view_range (for specific sections), or jq (for JSON) to examine portions of the output.

Preview (first 500 chars):
12:13:54.247 [main] INFO org.springframework.test.context.support.AnnotationConfigContextLoaderUtils -- Could not detect default configuration classes for test class [com.taskflow.slice.ProjectControllerTest]: ProjectControllerTest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
12:13:54.420 [main] INFO org.springframework.boot.test.context.SpringBootTestContextBootstrapper -- Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication fo
<shellId: 4 completed with exit code 1>

[cost: 3% used · $0.29 left]
```

</details>


---

<sub>1m 10s</sub>

### `bash`

**Lee el error final de la suite Maven**

`$ tail -n 120 /tmp/1796667240205-copilot-tool-output-105936-af98f495-fab9-4d7f-b12d-2508ef36210d.txt`

<details>
<summary>122 lines</summary>

```
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.project_id=?
Hibernate: insert into projects (created_at,description,name,owner_id,id) values (?,?,?,?,default)
Hibernate: select p1_0.id,p1_0.created_at,p1_0.description,p1_0.name,p1_0.owner_id from projects p1_0 where p1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.assignee_id=? and t1_0.status=?
Hibernate: insert into projects (created_at,description,name,owner_id,id) values (?,?,?,?,default)
Hibernate: select p1_0.id,p1_0.created_at,p1_0.description,p1_0.name,p1_0.owner_id from projects p1_0 where p1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: insert into projects (created_at,description,name,owner_id,id) values (?,?,?,?,default)
Hibernate: select p1_0.id,p1_0.created_at,p1_0.description,p1_0.name,p1_0.owner_id from projects p1_0 where p1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.status=?
Hibernate: insert into projects (created_at,description,name,owner_id,id) values (?,?,?,?,default)
Hibernate: select p1_0.id,p1_0.created_at,p1_0.description,p1_0.name,p1_0.owner_id from projects p1_0 where p1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.status=?
Hibernate: insert into projects (created_at,description,name,owner_id,id) values (?,?,?,?,default)
Hibernate: select p1_0.id,p1_0.created_at,p1_0.description,p1_0.name,p1_0.owner_id from projects p1_0 where p1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.status=?
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.assignee_id=? and t1_0.status=?
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: insert into projects (created_at,description,name,owner_id,id) values (?,?,?,?,default)
Hibernate: select p1_0.id,p1_0.created_at,p1_0.description,p1_0.name,p1_0.owner_id from projects p1_0 where p1_0.id=?
Hibernate: insert into tasks (assignee_id,description,due_date,priority,project_id,status,title,id) values (?,?,?,?,?,?,?,default)
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
Hibernate: select t1_0.id,t1_0.assignee_id,t1_0.description,t1_0.due_date,t1_0.priority,t1_0.project_id,t1_0.status,t1_0.title from tasks t1_0 where t1_0.id=?
2026-12-07T12:14:00.241-06:00  INFO 106497 --- [taskflow-api] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.taskflow.slice.TaskControllerTest]: TaskControllerTest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-12-07T12:14:00.249-06:00  INFO 106497 --- [taskflow-api] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication for test class com.taskflow.slice.TaskControllerTest
2026-12-07T12:14:00.336-06:00  INFO 106497 --- [taskflow-api] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.taskflow.slice.ProjectSummaryControllerTest]: ProjectSummaryControllerTest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-12-07T12:14:00.341-06:00  INFO 106497 --- [taskflow-api] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication for test class com.taskflow.slice.ProjectSummaryControllerTest
2026-12-07T12:14:00.361-06:00  INFO 106497 --- [taskflow-api] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.taskflow.integration.AuthControllerTest]: AuthControllerTest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-12-07T12:14:00.369-06:00  INFO 106497 --- [taskflow-api] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication for test class com.taskflow.integration.AuthControllerTest
2026-12-07T12:14:00.387-06:00  INFO 106497 --- [taskflow-api] [           main] c.t.integration.AuthControllerTest       : Starting AuthControllerTest using Java 21.0.13.1 with PID 106497 (started by bruno in /home/bruno/academia/taskflow-copilot-brunoanc)
2026-12-07T12:14:00.388-06:00  INFO 106497 --- [taskflow-api] [           main] c.t.integration.AuthControllerTest       : The following 1 profile is active: "test"
2026-12-07T12:14:00.638-06:00  INFO 106497 --- [taskflow-api] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Bootstrapping Spring Data JPA repositories in DEFAULT mode.
2026-12-07T12:14:00.643-06:00  INFO 106497 --- [taskflow-api] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 4 ms. Found 3 JPA repository interfaces.
2026-12-07T12:14:00.838-06:00  INFO 106497 --- [taskflow-api] [           main] o.hibernate.jpa.internal.util.LogHelper  : HHH000204: Processing PersistenceUnitInfo [name: default]
2026-12-07T12:14:00.840-06:00  INFO 106497 --- [taskflow-api] [           main] o.h.c.internal.RegionFactoryInitiator    : HHH000026: Second-level cache disabled
2026-12-07T12:14:00.844-06:00  INFO 106497 --- [taskflow-api] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-12-07T12:14:00.846-06:00  INFO 106497 --- [taskflow-api] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-1 - Starting...
2026-12-07T12:14:00.861-06:00  INFO 106497 --- [taskflow-api] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-1 - Added connection conn14: url=jdbc:h2:mem:taskflow-test-359d5ca8-eb59-4fa1-a4b2-46c795d35a2a user=SA
2026-12-07T12:14:00.862-06:00  INFO 106497 --- [taskflow-api] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-1 - Start completed.
2026-12-07T12:14:00.870-06:00  INFO 106497 --- [taskflow-api] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [Connecting through datasource 'HikariDataSource (HikariPool-1)']
	Database driver: undefined/unknown
	Database version: 2.3.232
	Autocommit mode: undefined/unknown
	Isolation level: undefined/unknown
	Minimum pool size: undefined/unknown
	Maximum pool size: undefined/unknown
2026-12-07T12:14:00.895-06:00  INFO 106497 --- [taskflow-api] [           main] o.h.e.t.j.p.i.JtaPlatformInitiator       : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-12-07T12:14:00.912-06:00  INFO 106497 --- [taskflow-api] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-12-07T12:14:00.978-06:00  INFO 106497 --- [taskflow-api] [           main] r$InitializeUserDetailsManagerConfigurer : Global AuthenticationManager configured with UserDetailsService bean with name jpaUserDetailsService
2026-12-07T12:14:01.061-06:00  INFO 106497 --- [taskflow-api] [           main] o.s.b.a.w.s.WelcomePageHandlerMapping    : Adding welcome page: class path resource [static/index.html]
2026-12-07T12:14:01.302-06:00  INFO 106497 --- [taskflow-api] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-12-07T12:14:01.302-06:00  INFO 106497 --- [taskflow-api] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-12-07T12:14:01.302-06:00  INFO 106497 --- [taskflow-api] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 0 ms
2026-12-07T12:14:01.313-06:00  INFO 106497 --- [taskflow-api] [           main] c.t.integration.AuthControllerTest       : Started AuthControllerTest in 0.941 seconds (process running for 7.811)
2026-12-07T12:14:02.009-06:00  INFO 106497 --- [taskflow-api] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.taskflow.integration.FlujoCompletoE2ETest]: FlujoCompletoE2ETest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-12-07T12:14:02.011-06:00  INFO 106497 --- [taskflow-api] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication for test class com.taskflow.integration.FlujoCompletoE2ETest
2026-12-07T12:14:02.210-06:00  INFO 106497 --- [taskflow-api] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.taskflow.integration.SecurityRulesTest]: SecurityRulesTest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-12-07T12:14:02.213-06:00  INFO 106497 --- [taskflow-api] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication for test class com.taskflow.integration.SecurityRulesTest
2026-12-07T12:14:02.560-06:00  INFO 106497 --- [taskflow-api] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.taskflow.integration.TaskflowApiApplicationTests]: TaskflowApiApplicationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-12-07T12:14:02.562-06:00  INFO 106497 --- [taskflow-api] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication for test class com.taskflow.integration.TaskflowApiApplicationTests
2026-12-07T12:14:02.576-06:00  INFO 106497 --- [taskflow-api] [           main] c.t.i.TaskflowApiApplicationTests        : Starting TaskflowApiApplicationTests using Java 21.0.13.1 with PID 106497 (started by bruno in /home/bruno/academia/taskflow-copilot-brunoanc)
2026-12-07T12:14:02.576-06:00  INFO 106497 --- [taskflow-api] [           main] c.t.i.TaskflowApiApplicationTests        : The following 1 profile is active: "test"
2026-12-07T12:14:02.653-06:00  INFO 106497 --- [taskflow-api] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Bootstrapping Spring Data JPA repositories in DEFAULT mode.
2026-12-07T12:14:02.658-06:00  INFO 106497 --- [taskflow-api] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 4 ms. Found 3 JPA repository interfaces.
2026-12-07T12:14:02.706-06:00  INFO 106497 --- [taskflow-api] [           main] o.hibernate.jpa.internal.util.LogHelper  : HHH000204: Processing PersistenceUnitInfo [name: default]
2026-12-07T12:14:02.707-06:00  INFO 106497 --- [taskflow-api] [           main] o.h.c.internal.RegionFactoryInitiator    : HHH000026: Second-level cache disabled
2026-12-07T12:14:02.711-06:00  INFO 106497 --- [taskflow-api] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-12-07T12:14:02.711-06:00  INFO 106497 --- [taskflow-api] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-2 - Starting...
2026-12-07T12:14:02.713-06:00  INFO 106497 --- [taskflow-api] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-2 - Added connection conn24: url=jdbc:h2:mem:taskflow-test-7edcb527-0544-485d-8dbe-d0f69c88c3a9 user=SA
2026-12-07T12:14:02.713-06:00  INFO 106497 --- [taskflow-api] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-2 - Start completed.
2026-12-07T12:14:02.714-06:00  INFO 106497 --- [taskflow-api] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [Connecting through datasource 'HikariDataSource (HikariPool-2)']
	Database driver: undefined/unknown
	Database version: 2.3.232
	Autocommit mode: undefined/unknown
	Isolation level: undefined/unknown
	Minimum pool size: undefined/unknown
	Maximum pool size: undefined/unknown
2026-12-07T12:14:02.736-06:00  INFO 106497 --- [taskflow-api] [           main] o.h.e.t.j.p.i.JtaPlatformInitiator       : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-12-07T12:14:02.740-06:00  INFO 106497 --- [taskflow-api] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-12-07T12:14:02.776-06:00  INFO 106497 --- [taskflow-api] [           main] r$InitializeUserDetailsManagerConfigurer : Global AuthenticationManager configured with UserDetailsService bean with name jpaUserDetailsService
2026-12-07T12:14:02.795-06:00  INFO 106497 --- [taskflow-api] [           main] o.s.b.a.w.s.WelcomePageHandlerMapping    : Adding welcome page: class path resource [static/index.html]
2026-12-07T12:14:02.899-06:00  INFO 106497 --- [taskflow-api] [           main] c.t.i.TaskflowApiApplicationTests        : Started TaskflowApiApplicationTests in 0.335 seconds (process running for 9.396)
2026-12-07T12:14:03.070-06:00  INFO 106497 --- [taskflow-api] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.taskflow.integration.ProjectSummarySecurityTest]: ProjectSummarySecurityTest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-12-07T12:14:03.073-06:00  INFO 106497 --- [taskflow-api] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication for test class com.taskflow.integration.ProjectSummarySecurityTest
2026-12-07T12:14:03.079-06:00  INFO 106497 --- [taskflow-api] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.taskflow.integration.InfoControllerTest]: InfoControllerTest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-12-07T12:14:03.082-06:00  INFO 106497 --- [taskflow-api] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication for test class com.taskflow.integration.InfoControllerTest
[ERROR] Failures: 
[ERROR]   ReasignarTareaControllerTest.patchAssignee_sinAssigneeId_devuelve400YSinReasignar:90 No value at JSON path "$.errors.assigneeId"
[ERROR] Tests run: 84, Failures: 1, Errors: 0, Skipped: 0
[ERROR] Failed to execute goal org.apache.maven.plugins:maven-surefire-plugin:3.5.3:test (default-test) on project taskflow-api: There are test failures.
[ERROR] 
[ERROR] See /home/bruno/academia/taskflow-copilot-brunoanc/target/surefire-reports for the individual test results.
[ERROR] See dump files (if any exist) [date].dump, [date]-jvmRun[N].dump and [date].dumpstream.
[ERROR] -> [Help 1]
[ERROR] 
[ERROR] To see the full stack trace of the errors, re-run Maven with the -e switch.
[ERROR] Re-run Maven using the -X switch to enable full debug logging.
[ERROR] 
[ERROR] For more information about the errors and possible solutions, please read the following articles:
[ERROR] [Help 1] http://cwiki.apache.org/confluence/display/MAVEN/MojoFailureException
<shellId: 5 completed with exit code 0>

[cost: 3% used · $0.29 left]
```

</details>


---

<sub>1m 12s</sub>

### Copilot

La suite detectó un único fallo en la expectativa del JSON de validación; revisaré el contrato existente del advice y ajustaré solo la prueba nueva.

---

<sub>1m 12s</sub>

### `bash`

**Confirma la forma real de los errores de validación**

`$ sed -n '1,240p' src/main/java/com/taskflow/advice/GlobalExceptionHandler.java && printf '\n--- Validación en pruebas existentes ---\n' && grep -R -n 'errors\|fieldErrors\|getField' src/test/java/com/taskflow/slice src/main/java/com/taskflow/advice | head -80`

<details>
<summary>126 lines</summary>

```
package com.taskflow.advice;

import com.taskflow.dto.ErrorResponse;
import com.taskflow.exception.ProjectNotFoundException;
import com.taskflow.exception.TaskNotFoundException;
import com.taskflow.exception.TaskStateException;
import com.taskflow.exception.TaskValidationException;
import com.taskflow.exception.UsernameAlreadyExistsException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.List;

/**
 * GlobalExceptionHandler — el INTERCEPTOR GLOBAL de excepciones de la API. Centraliza en un solo
 * lugar lo que sin él queda disperso: el 404 a mano en cada controller, el 400 default feo de Boot,
 * y la TaskValidationException dando 500.
 *
 * @RestControllerAdvice = @ControllerAdvice + @ResponseBody: cada método devuelve el cuerpo JSON
 * directo. Cada @ExceptionHandler ataja UN tipo (o una lista de tipos) y lo traduce al ErrorResponse
 * uniforme con su status. Spring elige el handler MÁS ESPECÍFICO declarado.
 *
 * Mapa de decisión de status:
 *   400 = el request está mal construido/formato   (Bean Validation, JSON malformado, tipo ilegible)
 *   404 = el recurso no existe
 *   422 = el request es impecable, pero el ESTADO del negocio dice "no" (regla de estado)
 *
 * Lección "el advice tragón": NO declaramos un handler de Exception.class
 * "por si acaso" — se tragaría los 400/404 que Spring ya lanza (HttpMessageNotReadableException,
 * NoResourceFoundException) y los volvería 500. Regla: maneja lo que CONOCES; deja que Spring
 * responda su default para lo que no. Si algún día declaras el genérico, declara TAMBIÉN explícitas
 * las de Spring que te importan (como estas de abajo) y re-prueba los casos de error.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 404 — recurso inexistente. Un solo handler para las dos excepciones de "no encontrado". */
    @ExceptionHandler({TaskNotFoundException.class, ProjectNotFoundException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(RuntimeException ex) {
        return construir(HttpStatus.NOT_FOUND, ex.getMessage(), List.of());
    }

    /**
     * 400 — reglas de dominio violadas al CREAR/EDITAR (título fuera de rango, projectId nulo,
     * dueDate en el pasado al crear). Es la checked TaskValidationException subiendo desde
     * Task.crear/constructor: aquí es donde "la fecha pasada da 400".
     */
    @ExceptionHandler(TaskValidationException.class)
    public ResponseEntity<ErrorResponse> handleTaskValidation(TaskValidationException ex) {
        return construir(HttpStatus.BAD_REQUEST, ex.getMessage(), List.of());
    }

    /**
     * 400 con DETALLE POR CAMPO — falló @Valid en un @RequestBody (Bean Validation en la frontera).
     * getFieldErrors() + stream map a "campo: mensaje": el cuerpo default de Boot,
     * feo y sin detalle, se vuelve una lista accionable de qué campo falló y por qué.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBeanValidation(MethodArgumentNotValidException ex) {
        List<String> errores = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .toList();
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
    }

    /**
     * 400 para un path variable de tipo ilegible: GET /tasks/abc (id no numérico) sin este handler da
     * un 400 default sin cuerpo uniforme; aquí lo unificamos al ErrorResponse.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return construir(HttpStatus.BAD_REQUEST,
                "El parámetro '" + ex.getName() + "' tiene un valor ilegible.", List.of());
    }

    /** Fábrica del cuerpo uniforme: mismo formato para todos los status. */
    private ResponseEntity<ErrorResponse> construir(HttpStatus status, String message, List<String> errors) {
        ErrorResponse cuerpo = new ErrorResponse(Instant.now(), status.value(), message, errors);
        return ResponseEntity.status(status).body(cuerpo);
    }
}

--- Validación en pruebas existentes ---
src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java:90:                .andExpect(jsonPath("$.errors.assigneeId").exists());
src/test/java/com/taskflow/slice/ProjectControllerTest.java:132:                .andExpect(jsonPath("$.errors[0]").value(containsString("name")));
src/main/java/com/taskflow/advice/GlobalExceptionHandler.java:62:     * getFieldErrors() + stream map a "campo: mensaje": el cuerpo default de Boot,
src/main/java/com/taskflow/advice/GlobalExceptionHandler.java:67:        List<String> errores = ex.getBindingResult().getFieldErrors().stream()
src/main/java/com/taskflow/advice/GlobalExceptionHandler.java:68:                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
src/main/java/com/taskflow/advice/GlobalExceptionHandler.java:124:    private ResponseEntity<ErrorResponse> construir(HttpStatus status, String message, List<String> errors) {
src/main/java/com/taskflow/advice/GlobalExceptionHandler.java:125:        ErrorResponse cuerpo = new ErrorResponse(Instant.now(), status.value(), message, errors);
<shellId: 6 completed with exit code 0>

[cost: 4% used · $0.29 left]
```

</details>


---

<sub>1m 20s</sub>

### `apply_patch`

<details>
<summary>Arguments</summary>

```json
"*** Begin Patch\n*** Update File: src/main/java/com/taskflow/controller/TaskController.java\n@@\n-import com.taskflow.dto.TaskRequest;\n-import com.taskflow.dto.TaskResponse;\n import com.taskflow.dto.TaskAssigneeUpdateRequest;\n+import com.taskflow.dto.TaskRequest;\n+import com.taskflow.dto.TaskResponse;\n*** Update File: src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java\n@@\n package com.taskflow.slice;\n \n+import com.taskflow.controller.TaskController;\n import com.taskflow.exception.TaskStateException;\n+import com.taskflow.exception.TaskValidationException;\n import com.taskflow.model.Priority;\n import com.taskflow.model.Task;\n import com.taskflow.model.TaskStatus;\n@@\n import static org.mockito.Mockito.verify;\n import static org.mockito.Mockito.when;\n+import static org.hamcrest.Matchers.containsString;\n import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;\n@@\n-@WebMvcTest(com.taskflow.controller.TaskController.class)\n+@WebMvcTest(TaskController.class)\n@@\n     void patchAssignee_sinAssigneeId_devuelve400YSinReasignar() throws Exception {\n         mockMvc.perform(patch(\"/tasks/6/assignee\")\n                         .contentType(MediaType.APPLICATION_JSON)\n                         .content(\"{}\"))\n                 .andExpect(status().isBadRequest())\n-                .andExpect(jsonPath(\"$.errors.assigneeId\").exists());\n+                .andExpect(jsonPath(\"$.errors[0]\").value(containsString(\"assigneeId\")));\n+\n+        mockMvc.perform(patch(\"/tasks/6/assignee\")\n+                        .contentType(MediaType.APPLICATION_JSON)\n+                        .content(\"{\\\"assigneeId\\\":0}\"))\n+                .andExpect(status().isBadRequest())\n+                .andExpect(jsonPath(\"$.errors[0]\").value(containsString(\"assigneeId\")));\n \n-        verify(taskService, never()).reasignar(any(Task.class), eq(2L));\n+        verify(taskService, never()).reasignar(any(Task.class), any(Long.class));\n     }\n \n-    private Task tarea(Long id, TaskStatus status, Long assigneeId) throws Exception {\n+    private Task tarea(Long id, TaskStatus status, Long assigneeId) throws TaskValidationException {\n*** End Patch\n"
```

</details>

```
Modified 2 file(s): /home/bruno/academia/taskflow-copilot-brunoanc/src/main/java/com/taskflow/controller/TaskController.java, /home/bruno/academia/taskflow-copilot-brunoanc/src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java

[cost: 4% used · $0.29 left]
```


---

<sub>1m 36s</sub>

### `bash`

**Repite toda la suite tras corregir la expectativa de validación**

`$ mvn -q test`

<details>
<summary>7 lines</summary>

```
Output too large to read at once (30.6 KB). Saved to: /tmp/1796667269417-copilot-tool-output-105936-46a23250-56c9-4a8b-8e72-b4c012a441a8.txt
Consider using tools like rg (for searching), head/tail (for viewing start/end), view with view_range (for specific sections), or jq (for JSON) to examine portions of the output.

Preview (first 500 chars):
12:14:23.749 [main] INFO org.springframework.test.context.support.AnnotationConfigContextLoaderUtils -- Could not detect default configuration classes for test class [com.taskflow.slice.ProjectControllerTest]: ProjectControllerTest does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
12:14:23.925 [main] INFO org.springframework.boot.test.context.SpringBootTestContextBootstrapper -- Found @SpringBootConfiguration com.taskflow.TaskflowApiApplication fo
<shellId: 7 completed with exit code 0>

[cost: 4% used · $0.29 left]
```

</details>


---

<sub>1m 40s</sub>

### `bash`

**Verifica el diff final y que solo cambió el alcance pedido**

`$ git status --short && git diff --check && git diff --stat && git diff -- src/main/java/com/taskflow/controller/TaskController.java src/main/java/com/taskflow/service/TaskService.java`

<details>
<summary>58 lines</summary>

```diff
 M src/main/java/com/taskflow/controller/TaskController.java
 M src/main/java/com/taskflow/service/TaskService.java
?? src/main/java/com/taskflow/dto/TaskAssigneeUpdateRequest.java
?? src/test/java/com/taskflow/slice/ReasignarTareaControllerTest.java
?? src/test/java/com/taskflow/unit/ReasignarTareaServiceTest.java
 src/main/java/com/taskflow/controller/TaskController.java | 13 +++++++++++++
 src/main/java/com/taskflow/service/TaskService.java       | 11 +++++++++++
 2 files changed, 24 insertions(+)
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
<shellId: 8 completed with exit code 0>

[cost: 4% used · $0.29 left]
```

</details>


---

<sub>1m 44s</sub>

### Copilot

Implementado `PATCH /tasks/{id}/assignee`: valida `assigneeId`, devuelve 404 si no existe la tarea y 422 si está terminada.

**Archivos modificados:** `TaskController.java`, `TaskService.java`.  
**Archivos creados:** `TaskAssigneeUpdateRequest.java`, `ReasignarTareaServiceTest.java`, `ReasignarTareaControllerTest.java`.

`mvn -q test` pasó.

---

<sub>Generated by [GitHub Copilot CLI](https://github.com/features/copilot/cli)</sub>
