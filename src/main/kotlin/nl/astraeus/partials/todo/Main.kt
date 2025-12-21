package nl.astraeus.partials.todo

import nl.astraeus.partials.createPartialsServer

fun main() {
  val server = createPartialsServer(
    8889,
    { TodoSession() },
      "/index" to TodoPage::class,
    resourceBasePath = ""
  )

  server.start()
}
