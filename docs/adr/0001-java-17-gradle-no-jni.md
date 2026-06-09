# ADR 0001: Java 17, Gradle, No JNI

## Decision

Use Java 17, Gradle multi-module builds, JUnit 5, AssertJ, and no JNI.

## Rationale

The repo is a teaching companion. Pure Java keeps the implementation inspectable and avoids
native dependencies that are unrelated to Chubby's coordination semantics.
