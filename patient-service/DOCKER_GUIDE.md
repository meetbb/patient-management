# Docker, Explained for This Project

You've been running into Docker errors without a mental model of what Docker is actually doing underneath. This document builds that model from scratch, using your own `patient-service` and `patient-service-db` as the running example.

## 1. The problem Docker solves

Before Docker: "it works on my machine" is a real, constant problem. Your laptop has Java 21, Maven, a specific OS, specific libraries. Someone else's laptop — or your production server — might not. Software that depends on *exactly* matching environments is fragile to move around.

Docker's answer: package the application **together with everything it needs to run** (the OS libraries, the Java runtime, your compiled code) into one self-contained unit. That unit runs identically whether it's on your laptop, a teammate's laptop, or a cloud server — because it's not relying on whatever happens to be installed on the host machine. It brings its own.

## 2. Three words you keep seeing: Image, Container, Dockerfile

These three are the core vocabulary, and almost every Docker error traces back to confusing one for another.

- **Dockerfile** — a text recipe. A list of steps: "start from this base, copy these files in, run this command, expose this port." You write this once.
- **Image** — the result of *baking* that recipe. A frozen, read-only snapshot containing your app and everything it needs. Think of it like a snapshot/template — not running, just sitting there ready to be used. `docker build` turns a Dockerfile into an image.
- **Container** — a *running instance* of an image. If the image is a class, the container is an object created from it. `docker run` takes an image and actually starts it executing as a live process. You can start multiple containers from the same image, just like you can create multiple objects from the same class.

```
Dockerfile  --(docker build)-->  Image  --(docker run)-->  Container (running)
  (recipe)                      (frozen snapshot)             (live process)
```

Every error you've hit so far has been at one of these two arrows — either *building* the image (resolving the recipe) or *running* a container from it.

## 3. Walking through your actual Dockerfile

```dockerfile
FROM maven:3.9.9-eclipse-temurin-21 AS builder

WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package

FROM eclipse-temurin:21-jre AS runner

WORKDIR /app
COPY --from=builder ./app/target/patient-service-0.0.1-SNAPSHOT.jar ./app.jar
EXPOSE 4000
ENTRYPOINT ["java", "-jar", "app.jar"]
```

This is a **multi-stage build** — notice there are two `FROM` lines. Why two stages instead of one?

**Stage 1 — `builder`**: Starts from an image that has Maven *and* the JDK installed (`maven:3.9.9-eclipse-temurin-21`), because compiling your Java code requires both. It copies in `pom.xml` and your source code, then runs `mvn clean package` to produce the `.jar` file — exactly what you'd do locally, just inside a container instead of on your laptop.

**Stage 2 — `runner`**: Starts completely fresh, from a *much smaller* image that only has a JRE (`eclipse-temurin:21-jre` — Java Runtime Environment, no compiler, no Maven). It then copies **only the finished `.jar` file** out of the builder stage (`COPY --from=builder ...`) — none of the Maven cache, source code, or build tools come along.

Why bother with two stages instead of one? Because Maven, the full JDK, and all your downloaded dependencies add hundreds of MB that are completely useless once you have the final `.jar`. The `runner` stage throws all of that away and keeps only what's needed to *execute* the app — a smaller, faster-to-ship, more secure final image (fewer tools installed = smaller attack surface).

`EXPOSE 4000` documents that the app listens on port 4000 inside the container (matches `server.port=4000` in your `application.properties`).

`ENTRYPOINT ["java", "-jar", "app.jar"]` is the command that runs the moment a container starts from this image — literally the same command you'd type yourself to run the jar locally.

## 4. Why your builds kept failing: base images have to actually exist

Both failures you hit were variations on the same root issue: **a `FROM` line pointing at a base image that doesn't exist (anymore, or at all) in that exact spelling.**

- `openjdk:21-jdk` failed to resolve because the official `openjdk` Docker Hub repository never published that exact tag combination for Java 21 — that project is largely frozen/deprecated. Docker tries to download ("pull") that image to use as your base, can't find it by that name, and the whole build stops right there — before any of *your* code is even touched.
- The fix was switching to `eclipse-temurin`, a well-maintained, actively published set of OpenJDK builds, with real, documented tags like `21-jre` and `21-jdk-temurin`.

**The lesson:** every `FROM <image>:<tag>` is Docker reaching out to a registry (Docker Hub by default) and asking "do you have exactly this image name and exactly this tag?" If the answer is no, the build fails immediately with a "not found" error — this has nothing to do with your source code or your `pom.xml`. Always sanity-check base image names/tags against the actual registry (hub.docker.com) before trusting a tutorial or memory.

## 5. Images vs. containers, applied to your Postgres bug

Your `patient-service-db` issue is the clearest real-world illustration of the image/container distinction, plus a third concept: **volumes**.

- The **image** `postgres:latest` happened to be Postgres version 19 at the time you pulled it (`:latest` always points at whichever version was most recently published — a moving target, not a fixed one).
- The **container** is what you get when that image actually runs — and on startup, Postgres looks at where its data lives on disk.
- A **volume** (or bind mount) is how a container keeps data *after* it stops. Containers are meant to be disposable — stop one, delete it, start a new one from the same image, and by default everything inside it is gone. A volume is a folder on your actual host machine (or a Docker-managed storage area) that gets attached into the container's filesystem, so data written there survives even when the container itself is deleted and recreated. This is exactly how your Postgres data persists between `docker run`s instead of vanishing every time the container restarts.

Your specific failure: Postgres 18+ images changed *where inside the container* they expect that persistent folder to be mounted. Your setup had leftover data sitting at the *old* expected location, mounted alongside a *new-style* volume — Postgres saw data in a place it no longer trusted and refused to start rather than risk corrupting it. The fix was pinning back to `postgres:16`, matching the image version to the data layout that was already on disk.

**The lesson:** `:latest` is convenient but dangerous for anything stateful (like a database) — it can silently jump you to a new major version on a routine `docker pull`, and major versions often aren't backward-compatible with old data. Pin explicit versions (`postgres:16`, not `postgres:latest`) for anything where that matters.

## 6. How this maps to your project as a whole

Right now you have, conceptually, two separate pieces that need to talk to each other over the network:

- `patient-service` — your Spring Boot app, built from its `Dockerfile` into an image, run as a container.
- `patient-service-db` — a Postgres database, run as a container directly from the official `postgres` image (no custom Dockerfile needed, since you're not changing Postgres itself — just configuring it with environment variables like `POSTGRES_USER`).

You connected them on a Docker **network** named `internal` — this is Docker's way of letting containers find and talk to each other by name (e.g., your app can reach the database at a hostname like `patient-service-db`, the container's name) without exposing that communication to the outside world. Only the ports you explicitly publish (like `-p 5000:5432`) are reachable from your actual laptop/browser.

Worth noting: your `application.properties` currently has every datasource line commented out. Once you're ready to connect `patient-service` to the `patient-service-db` container, you'll need to either uncomment and point those properties at Postgres (not H2), or supply them as environment variables when you run the `patient-service` container — that's a config task to tackle next, separate from Docker itself.

## 7. Quick reference: commands you've already used, named

| Command | What it actually does |
|---|---|
| `docker build -t patient-service .` | Reads the `Dockerfile` in the current directory, executes every step, produces an **image** tagged `patient-service`. |
| `docker run ... -d postgres:16` | Starts a new **container** from the `postgres:16` **image**, in the background (`-d`). |
| `docker ps -a` | Lists containers (running and stopped). |
| `docker logs <container>` | Shows the console output a container has produced — your first stop when something fails to start. |
| `docker inspect <container>` | Dumps full configuration of a container — mounts, env vars, network, ports. Useful for diagnosing exactly what a container was actually started with. |
| `docker rm <container>` | Deletes a stopped container (not the image — the image can be reused to create a new container). |

## 8. The one mental model to keep

> **A Dockerfile is a recipe. Building it gives you an image — a frozen, reusable template. Running that image gives you a container — a live, disposable process. Anything that needs to outlive a container (like database data) has to live in a volume, mounted in from outside.**

Every Docker error you hit, re-read through that lens, stops being mysterious: it's either "the recipe referenced something that doesn't exist" (build-time) or "the running container's view of the outside world (ports, volumes, network) doesn't match what it expects" (run-time).
