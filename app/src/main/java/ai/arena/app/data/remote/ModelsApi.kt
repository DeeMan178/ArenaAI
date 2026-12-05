package ai.arena.app.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.Url

/**
 * Retrofit-интерфейс для вспомогательных GET-запросов (список моделей и т.п.).
 * URL передаётся целиком, поэтому один экземпляр обслуживает всех провайдеров.
 */
interface ModelsApi {
    @GET
    suspend fun get(
        @Url url: String,
        @HeaderMap headers: Map<String, String>,
    ): Response<ResponseBody>
}
