# API

`openapi.json` describes every request. A test keeps it equal to the code. The local app shows it at http://localhost:8080/swagger-ui.html.

## Lists

Paged lists answer `{items, page, size, totalItems, totalPages}`. `page` starts at 0. `size` is 20 unless given, and at most 100. Values outside the range are refused with 400.

| List | Filters | Order |
| --- | --- | --- |
| `/questions` | `topic`, `difficulty`, `search` in the title | Title, then ID |
| `/admin/questions` | The same and `status`, plus old source checks | Title, or the oldest source check first when that filter is used |
| `/attempts` | None | Newest first |
| `/admin/audit` | None | Newest first |

The order cannot be chosen. The ID settles ties, so no row appears on two pages.

## Errors

Every error is `{timestamp, status, code, message, path, correlationId}`, with `fieldErrors` when fields are wrong. Programs should read `code`. `message` is for people and can change.
