# クラス図

`./gradlew generateDocs` で生成する。手で編集しない。

```mermaid
classDiagram
  class SpringBootTemplateApplication {
    +main(String[]) void
  }
  class ZipcloudClient {
    -Logger LOG
    -int OK
    -JsonMapper jsonMapper
    -RestClient restClient
    -fetch(String) byte[]
    -read(byte[]) ZipcloudResponse
    +search(String) List~Address~
  }
  class ZipcloudClientConfiguration {
    ~configure(Builder, ZipcloudProperties) Builder
    ~zipcloudClient(Builder, ZipcloudProperties, JsonMapper) ZipcloudClient
  }
  class ZipcloudException {
    -long serialVersionUID
  }
  class ZipcloudProperties {
    <<record>>
    -URI baseUrl
    -Duration connectTimeout
    -Duration readTimeout
    +baseUrl() URI
    +connectTimeout() Duration
    +readTimeout() Duration
  }
  class ZipcloudResponse {
    <<record>>
    -String message
    -List~Result~ results
    -int status
    +message() String
    +results() List~Result~
    +status() int
  }
  class Result {
    <<record>>
    -String address1
    -String address2
    -String address3
    -String zipcode
    +address1() String
    +address2() String
    +address3() String
    +zipcode() String
  }
  class ZipcloudTimeoutException {
    -long serialVersionUID
  }
  class Address {
    <<record>>
    -String city
    -String prefecture
    -String town
    -String zipcode
    +city() String
    +prefecture() String
    +town() String
    +zipcode() String
  }
  class AddressLookupFailedException {
    -long serialVersionUID
  }
  class AddressLookupTimeoutException {
    -long serialVersionUID
  }
  class AddressNotFoundException {
    -long serialVersionUID
  }
  class AddressService {
    -ZipcloudClient client
    +findByZipcode(String) List~Address~
  }
  class AddressController {
    -String PROBLEM
    -AddressService service
    ~addresses(String) List~Address~
  }
  class AddressExceptionHandler {
    ~failed(AddressLookupFailedException) ProblemDetail
    ~notFound(AddressNotFoundException) ProblemDetail
    -problem(HttpStatus, String, String) ProblemDetail
    ~timedOut(AddressLookupTimeoutException) ProblemDetail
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
    -String BAD_REQUEST
    -String BY_ID
    -String INVALID
    -String NOT_FOUND
    -String NOT_FOUND_CODE
    -String PROBLEM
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
  ZipcloudResponse --> ZipcloudResponse : results
  ZipcloudResponse --> Result : results
  ZipcloudException <|-- ZipcloudTimeoutException
  AddressService --> ZipcloudClient : client
  AddressController --> AddressService : service
  GreetingService --> GreetingRepository : repository
  GreetingController --> GreetingService : service
```
