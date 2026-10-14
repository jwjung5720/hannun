package app.hannun.core.domain.usecase

import app.hannun.core.domain.port.IdGenerator
import okhttp3.OkHttpClient

class BadUseCase(private val ids: IdGenerator, private val http: OkHttpClient)
