# my-architecture

`template/` is a multi-module Gradle project of Spring Boot 4 microservices on Java 25, using HTTP and Kafka between services. `setup.sh` copies it into a new lab.

```bash
./setup.sh <lab-name> [parent-dir] [package]
```

`./setup.sh rate-limiter` creates `./rate-limiter` with package `com.example.ratelimiter`. The service and class names stay `order` and `inventory`.

Change `template/` to change what future labs start with. Existing labs are not updated.
