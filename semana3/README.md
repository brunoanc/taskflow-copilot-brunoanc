# Proyecto final · Semana 3 · GitHub Copilot

**Alumno:** Bruno Ancona Sala · **Usuario de GitHub:** `brunoanc`

## 1. Qué construí

| | Feature | Especificación |
|---|---|---|
| [x] | `PATCH /tasks/{id}/assignee` — cambiar el responsable | [`specs/assignee.md`](../specs/assignee.md) |

## 2. El pull request

- **URL del PR (mergeado):** https://github.com/brunoanc/taskflow-copilot-brunoanc/pull/7
- **Commit del merge en `main`:** `78642ec Merge pull request #7 from brunoanc/feature/assignee`
- **Comentarios de Copilot code review:** 0 hallazgos activos. Veredicto: Approval recommended.

## 3. Cómo lo hice

| Paso | Qué hice | Evidencia |
|---|---|---|
| Rama y spec | `git switch -c feature/assignee` y copié la spec a `specs/` | `git log --oneline main..feature/assignee` (antes del merge) |
| Implementación | `copilot -p "/crear-endpoint-taskflow …"` con `gpt-6-luna` | [`sesion-implementacion.md`](sesion-implementacion.md), que contiene la línea `Skill "crear-endpoint-taskflow" loaded successfully` |
| Revisión | Agente `revisor` sobre `semana3/proyecto-final.diff` | [`revision.md`](revision.md), con veredicto `CAMBIOS PEDIDOS` |
| Tests | `mvn test` en verde | `Tests run: 84, Failures: 0, Errors: 0, Skipped: 0` |
| Comprobación REST | `verificar.ps1` con `casos-assignee.ps1` | Sección 5 de este documento |
| Code review | Copilot en el PR | [Pull request #7](https://github.com/brunoanc/taskflow-copilot-brunoanc/pull/7) |

## 4. Qué hizo el agente y qué corregí yo

| # | Qué hizo mal el agente (archivo) | Quién lo detectó | Cómo quedó corregido |
|---|---|---|---|
| 1 | Utilizó `any(Long.class)` para verificar que no se invocara el servicio con una solicitud inválida. Este matcher no acepta argumentos nulos (`ReasignarTareaControllerTest.java`). | Revisor | Solicité al agente aplicar el hallazgo 1 de la revisión, reforzando la comprobación de argumentos nulos. Commit: `fix: hallazgos del revisor`. |
| 2 | No comprobó explícitamente el cuerpo `{"assigneeId":null}` (`ReasignarTareaControllerTest.java`). | Revisor | Se atendió mediante el mismo prompt de corrección del hallazgo 1. La evidencia está en `correccion-revision.md`. |
| 3 | El slice no comprobaba la autenticación ni la persistencia del nuevo responsable, debido al uso de mocks y a la desactivación de los filtros de seguridad. | Revisor | Se decidió comprobar estos casos mediante REST, utilizando `casos-assignee.ps1`. El verificador confirmó tanto la persistencia del responsable como la respuesta 401 sin token. |

**Lo que el agente hizo bien a la primera:** implementó el endpoint siguiendo la skill, creó el DTO correspondiente y añadió seis tests distribuidos en dos clases nuevas, sin modificar ningún test preexistente. La suite pasó de 78 a 84 tests desde la primera implementación.

## 5. Comprobaciones REST

```text
Repositorio: /home/bruno/academia/taskflow-copilot-brunoanc
URL de la app: http://127.0.0.1:8080
Empaquetando con Maven (mvn -q package -DskipTests), tarda unos segundos...
App arrancando (PID 125791). Esperando a que /info responda...
App lista en 4 s.
[OK]    GET /tasks/overdue devuelve solo la tarea 7
[OK]    GET /tasks/unassigned devuelve las tareas 4 y 6
[OK]    GET /projects/1/summary
[OK]    GET /projects/2/summary
[OK]    GET /projects/3/summary
[OK]    GET /projects/99/summary responde 404
[OK]    GET /projects/1/summary sin token responde 401
[OK]    PATCH /tasks/4/assignee asigna a luis
[OK]    GET /tasks/4 conserva el responsable nuevo
[OK]    PATCH /tasks/4/status a DONE ahora responde 200
[OK]    PATCH /tasks/2/assignee (DONE) responde 422
[OK]    PATCH /tasks/99/assignee responde 404
[OK]    PATCH /tasks/6/assignee con {} responde 400 y nombra assigneeId
[OK]    PATCH /tasks/6/assignee con 0 responde 400
[OK]    PATCH /tasks/6/assignee sin token responde 401
App detenida (PID 125791).
[OK]    App apagada: el puerto 8080 ya no responde
RESULTADO: 16/16 OK
```

## 6. Créditos de la semana

| Qué | AI credits |
|---|---:|
| Usados en diciembre según github.com (incluye semanas anteriores si usaste Copilot antes) | 22.45 |
| Implementación con la skill (`AI Credits` del PF-2) | 1.42 |
| Revisión del `revisor` (`AI Credits` del PF-3) | 0.66 |
| Correcciones del PF-4 y del PF-6, si hubo (`AI Credits`) | 0.57 |
| **Total del proyecto final (CLI)** | **2.65** |
