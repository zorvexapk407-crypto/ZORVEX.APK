package com.example.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Abstraction over Kotlin coroutine dispatchers to keep ViewModels and repositories deterministic
 * under unit and Robolectric tests.
 */
interface DispatchersProvider {
  val main: CoroutineDispatcher
  val io: CoroutineDispatcher
  val default: CoroutineDispatcher
}

class DefaultDispatchersProvider : DispatchersProvider {
  override val main: CoroutineDispatcher = Dispatchers.Main.immediate
  override val io: CoroutineDispatcher = Dispatchers.IO
  override val default: CoroutineDispatcher = Dispatchers.Default
}
