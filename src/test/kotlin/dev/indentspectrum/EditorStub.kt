package dev.indentspectrum

import java.lang.reflect.Proxy

internal inline fun <reified T> stub(crossinline answer: (String, Any?) -> Any?): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) {
            _,
            method,
            args,
        ->
        answer(method.name, args?.firstOrNull())
    } as T
