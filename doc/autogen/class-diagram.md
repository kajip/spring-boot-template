# クラス図

`./gradlew generateDocs` で生成する。手で編集しない。

```mermaid
classDiagram
  class SpringBootTemplateApplication {
    +main(String[]) void
  }
  class Greeting {
    <<record>>
    -Long id
    -String message
    +id() Long
    +message() String
  }
  class GreetingRepository {
    <<interface>>
  }
  class GreetingNotFoundException {
    -long serialVersionUID
  }
  class GreetingService {
    -GreetingRepository repository
    +create(String) Greeting
    +delete(long) void
    +findAll() List~Greeting~
    +findById(long) Greeting
    -requireExisting(long) void
    +update(long, String) Greeting
  }
  class GreetingController {
    -String BY_ID
    -GreetingService service
    ~create(GreetingRequest) ResponseEntity~Greeting~
    ~delete(long) void
    ~greeting(long) Greeting
    ~greetings() List~Greeting~
    ~update(long, GreetingRequest) Greeting
  }
  class GreetingExceptionHandler {
    ~invalid(MethodArgumentNotValidException) ProblemDetail
    ~notFound(GreetingNotFoundException) ProblemDetail
  }
  class GreetingRequest {
    <<record>>
    -String message
    +message() String
  }
  class HelloController {
    ~hello() String
  }
  GreetingService --> GreetingRepository : repository
  GreetingController --> GreetingService : service
```
