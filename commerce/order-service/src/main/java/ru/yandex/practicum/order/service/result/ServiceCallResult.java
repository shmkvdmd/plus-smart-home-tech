package ru.yandex.practicum.order.service.result;

public sealed interface ServiceCallResult<T> {

    record Success<T>(T data) implements ServiceCallResult<T> {
    }

    record Failure<T>(String message, Throwable cause) implements ServiceCallResult<T> {
    }

    record Degraded<T>(Throwable cause) implements ServiceCallResult<T> {
    }
}
