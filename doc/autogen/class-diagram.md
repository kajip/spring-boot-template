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
    +findAll() List~Greeting~
    +findById(long) Greeting
  }
  class GreetingController {
    -GreetingService service
    ~create(GreetingRequest) ResponseEntity~Greeting~
    ~greeting(long) Greeting
    ~greetings() List~Greeting~
  }
  class GreetingExceptionHandler {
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
