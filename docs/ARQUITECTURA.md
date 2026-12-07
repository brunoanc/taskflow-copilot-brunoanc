# Arquitectura de TaskFlow

TaskFlow es una API REST con Spring Boot. La aplicación arranca en `TaskflowApiApplication` y organiza el código bajo `com.taskflow`: los controladores reciben HTTP, los servicios coordinan los casos de uso, los repositorios acceden a la base de datos y el modelo contiene las entidades y sus reglas.

## Capas y paquetes

| Paquete | Responsabilidad |
| --- | --- |
| `com.taskflow.controller` | Define las rutas HTTP y traduce entre peticiones y respuestas DTO. Por ejemplo, `TaskController` y `ProjectController`. |
| `com.taskflow.service` | Coordina los casos de uso y el acceso a repositorios. Incluye `TaskService`, `ProjectService` y `AuthService`. |
| `com.taskflow.repository` | Interfaces de Spring Data JPA para consultar y guardar entidades. `TaskRepository` y `ProjectRepository` heredan operaciones como `save` y `findById`. |
| `com.taskflow.model` | Entidades y conceptos del dominio: `Task`, `Project`, `User`, `TaskStatus`, `Priority` y `Role`. |
| `com.taskflow.dto` | Contratos de entrada y salida de la API. `TaskRequest` y `TaskResponse` separan el JSON de la entidad; los DTO de autenticación están en `com.taskflow.dto.auth`. |
| `com.taskflow.mapper` | Convierte DTOs en entidades y viceversa con mapeadores manuales, como `TaskMapper`. |
| `com.taskflow.security` | Autenticación JWT y autorización basada en datos: `JwtAuthenticationFilter`, `JwtService` y `ProjectSecurity`. |
| `com.taskflow.config` | Configura Spring Security y carga datos iniciales mediante `SecurityConfig` y `DataSeeder`. |
| `com.taskflow.advice` y `com.taskflow.exception` | Centraliza las respuestas de error con `GlobalExceptionHandler` y define excepciones del dominio y la aplicación. |

Los controladores devuelven DTOs, no entidades JPA. Esto mantiene el contrato HTTP separado del modelo y evita que la serialización intente recorrer relaciones JPA. Los DTO usan `record`, Bean Validation y `@Valid` en los cuerpos de las peticiones.

## Recorrido de `POST /projects/{projectId}/tasks`

1. **Seguridad de la petición.** Antes de que Spring MVC invoque el controlador, `JwtAuthenticationFilter` busca `Authorization: Bearer <token>`. Si el token es válido, autentica al usuario para el resto de la cadena. La ruta requiere autenticación.
2. **Validación y entrada HTTP.** `TaskController.createTask` recibe `projectId` del path y un `TaskRequest` del JSON. `@Valid` aplica las restricciones de forma del DTO, como título no vacío y prioridad obligatoria.
3. **Comprobación del proyecto.** El controlador consulta `ProjectService.buscarPorId(projectId)`. Si no existe, lanza `ProjectNotFoundException` y `GlobalExceptionHandler` devuelve 404.
4. **Creación del dominio.** El controlador llama a `TaskService.crear`. El servicio usa `TaskMapper.aEntidadNueva`, que invoca `Task.crear` con los datos del DTO y el `projectId` de la ruta. El cliente no elige ni el estado ni el proyecto en el cuerpo.
5. **Reglas y persistencia.** `Task.crear` construye la tarea en estado `TODO` y con id nulo. La entidad valida el título (de 3 a 120 caracteres), que exista un `projectId` y que la fecha límite no esté en el pasado. Si se incumple una regla, `TaskValidationException` se convierte en 400. Después, `TaskService` llama a `TaskRepository.save`; la implementación de Spring Data JPA persiste la entidad mediante Hibernate y la base de datos asigna el id.
6. **Respuesta.** El controlador convierte la entidad guardada con `TaskMapper.aResponse` y responde 201 con el DTO y la cabecera `Location`, que apunta a `/tasks/{id}`.

En ejecución local, `src/main/resources/application.yml` configura H2 en archivo. El perfil `test`, definido en `src/main/resources/application-test.yml`, usa H2 en memoria; los repositorios abstraen esas diferencias.

## Reglas de negocio

Las reglas propias de una tarea están junto a sus datos, en `Task` (`src/main/java/com/taskflow/model/Task.java`). `Task.crear` aplica las reglas de creación, incluida la fecha futura, y establece `TODO`; el constructor de rehidratación permite recuperar tareas cuya fecha ya pasó. `Task.setStatus` impide pasar a `DONE` sin responsable y `Task.estaVencida` calcula si una tarea está vencida.

`TaskRequest` valida la forma de la entrada HTTP. `TaskService` coordina el caso de uso y traduce la excepción de `Task.setStatus` a `TaskStateException`, que `GlobalExceptionHandler` responde como 422. Los controladores comprueban condiciones de la ruta, como que el proyecto exista; no duplican las reglas del modelo. La autorización para borrar proyectos es una regla basada en datos: `ProjectSecurity` comprueba el dueño y `@PreAuthorize` permite borrar al dueño o a un administrador.

## Seguridad con JWT

`SecurityConfig` define una cadena sin estado (`STATELESS`). Las rutas de autenticación, `/info`, Swagger, la consola H2 y los archivos estáticos son públicos; el resto requiere autenticación. `POST /projects/{projectId}/tasks` está protegido por esta regla general.

El cliente obtiene el token en `POST /auth/login`. `AuthService` delega la verificación de credenciales a Spring Security; `JpaUserDetailsService` carga el usuario desde la base de datos y las contraseñas se comparan con BCrypt. `JwtService` emite un token firmado con el username como `sub`, además de las fechas de emisión y expiración. El claim `role` es informativo: las autoridades para autorizar se cargan desde el usuario de la base de datos.

En cada petición protegida, `JwtAuthenticationFilter` valida firma y expiración, vuelve a cargar el usuario y coloca su autenticación en el contexto de Spring Security. Un token ausente o inválido produce 401; un usuario autenticado sin permiso recibe 403. El servidor no conserva una sesión entre peticiones.

## Organización de los tests

Los tests están en `src/test/java/com/taskflow`, separados por alcance:

- **Unitarios (`unit`).** JUnit y Mockito sin contexto Spring. `TaskValidationTest` comprueba las reglas de `Task`; `TaskServiceTest` y `ReportServiceTest` prueban la lógica de servicios con repositorios simulados.
- **Slices (`slice`).** `TaskControllerTest` y `ProjectControllerTest` usan `@WebMvcTest` para probar HTTP, validación y errores con servicios simulados. Desactivan los filtros para aislar la capa web; la seguridad real se prueba en integración. `TaskRepositoryTest` usa `@DataJpaTest` y una base H2 aislada para probar persistencia y consultas.
- **Integración (`integration`).** `@SpringBootTest` carga la aplicación completa con el perfil `test` y H2 en memoria. `SecurityRulesTest` prueba el filtro con JWT reales; `FlujoCompletoE2ETest` recorre registro, login, creación de proyecto y tarea, y cambio de estado. `AuthControllerTest` cubre registro y login, e `InfoControllerTest` y `TaskflowApiApplicationTests` comprueban el endpoint de información y el arranque del contexto.

`TaskRepositoryPostgresIT` ejecuta pruebas del repositorio contra PostgreSQL con Testcontainers. No forma parte de `mvn test` normal: requiere Docker y se activa explícitamente con `mvn test -Ddocker.tests=true`.
