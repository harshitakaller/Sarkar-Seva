package com.sarkarseva.app.core

class ApiException(
    val code: String,
    override val message: String,
    val statusCode: Int? = null,
) : Exception(message)
