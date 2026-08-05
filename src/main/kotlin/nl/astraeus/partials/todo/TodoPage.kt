package nl.astraeus.partials.todo

import io.undertow.server.HttpServerExchange
import kotlinx.html.ButtonType
import kotlinx.html.InputType
import kotlinx.html.a
import kotlinx.html.button
import kotlinx.html.classes
import kotlinx.html.div
import kotlinx.html.footer
import kotlinx.html.h1
import kotlinx.html.head
import kotlinx.html.header
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.li
import kotlinx.html.link
import kotlinx.html.script
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.title
import kotlinx.html.ul
import kotlinx.html.unsafe
import nl.astraeus.partials.createPartialsServer
import nl.astraeus.partials.web.Builder
import nl.astraeus.partials.web.PartialsPage
import nl.astraeus.partials.web.PartialsSession
import nl.astraeus.partials.web.onChange
import nl.astraeus.partials.web.onClick
import nl.astraeus.partials.web.onDoubleClick
import nl.astraeus.partials.web.onEnter
import nl.astraeus.partials.web.partial
import java.io.Serializable
import java.util.*

fun main() {
  val server = createPartialsServer(
    8889,
    { TodoSession() },
    "/index" to TodoPage::class,
    resourceBasePath = ""
  )

  server.start()
}

class TodoSession : PartialsSession()

enum class Selection(val title: String) : Serializable {
  ALL("All"),
  ACTIVE("Active"),
  COMPLETED("Completed")
}

private var nextTodoId = 0L
data class Todo(
  val dataId: String,
  var title: String,
  var completed: Boolean = false,
  var editing: Boolean = false
) : Serializable {
  val id: Long = ++nextTodoId
}

class TodoPageData(
  val todoList: MutableList<Todo> = ArrayList(),
  var selection: Selection = Selection.ALL,
  var editing: Todo? = null
) : Serializable

class TodoPage : PartialsPage<TodoSession, TodoPageData>({ TodoPageData() }) {

  override fun process(): String? {
    request.value("action") { action ->
      when (action) {
        "add-todo" -> {
          data.todoList.add(Todo("${Date().time}", request.get("newTodo") ?: ""))
          update(todoApp)
        }

        "edit-todo" -> {
          val todoId = request.get("todo") ?: return@value
          val todo = data.todoList.find { it.dataId == todoId } ?: return@value
          data.editing = todo
          update(todoList)
        }

        "delete-todo" -> {
          val todoId = request.get("todo") ?: return@value
          val todo = data.todoList.find { it.dataId == todoId } ?: return@value
          data.todoList.remove(todo)
          update(todoList)
        }

        "save-todo" -> {
          data.editing?.title = request.get("todoName") ?: ""
          data.editing = null
          update(todoList)
        }

        "toggle-todo" -> {
          val todoId = request.get("todo") ?: return@value
          val todo = data.todoList.find { it.dataId == todoId } ?: return@value
          todo.completed = !todo.completed
          update(todoList)
        }

        "clear-completed" -> {
          val todos = data.todoList.filter { it.completed }
          data.todoList.removeAll(todos)
          update(todoList)
        }

        "filter-todos" -> {
          val selection = request.get("selection") ?: return@value
          data.selection = Selection.valueOf(selection)
          update(todoApp)
        }
      }
    }
    return null
  }

  override fun Builder.headContent() {
    head {
      id = "page-head"
      title {
        id = "page-title"
        +"Kotlin Partials Todo"
      }
      link {
        rel = "stylesheet"
        href = "/static/index.css"
      }
    }
  }

  private fun getItemsLeft(): Int = data.todoList.count { todo -> !todo.completed }

  override fun Builder.content(exchange: HttpServerExchange) {
    partial(todoApp)
  }

  val todoApp by partial { _, _ ->
    section(classes = "todoapp") {
      id = "todo-app"

      header(classes = "header") {
        h1 { +"todos" }
        input(classes = "new-todo") {
          id = "todoInput"
          name = "newTodo"
          value = ""
          placeholder = "What needs to be done?"
          autoFocus = true

          onEnter("action" to "add-todo")
        }
        if (data.editing == null) {
          script {
            unsafe {
              +"""
              requestAnimationFrame(() => {
                todoInput.focus();
              });
            """.trimIndent()
            }
          }
        }
      }

      section(classes = "main") {
        input(classes = "toggle-all") {
          type = InputType.checkBox
        }
        label {
          htmlFor = "toggle-all"
          +"Mark all as complete"
        }
        partial(todoList)
      }

      footer(classes = "footer") {
        span(classes = "todo-count") {
          when (getItemsLeft()) {
            0 -> {
              +"No items"
            }

            1 -> {
              +"1 item left"
            }

            else ->
              +"${getItemsLeft()} items left"
          }
        }
        ul(classes = "filters") {
          for (selection in Selection.entries) {
            li {
              a {
                if (selection == data.selection) {
                  classes = classes + "selected"
                }
                href = "#"

                onClick("action" to "filter-todos", "selection" to selection.name)

                +selection.title
              }
            }
          }
        }
        button(classes = "clear-completed") {
          type = ButtonType.button
          onClick("action" to "clear-completed")

          +"Clear completed"
        }
      }
    }
  }

  val todoList by partial { _, _ ->
    ul(classes = "todo-list") {
      id = "todo-list"
      for (todo in data.todoList) {
        if (data.selection == Selection.ALL ||
          (todo.completed && data.selection == Selection.COMPLETED) ||
          (!todo.completed && data.selection == Selection.ACTIVE)
        ) {

          partial(todoPartial, todo, todo.id)
        }
      }
    }
  }

  val todoPartial by partial { todo, todoId ->
    check(todo is Todo)

    li {
      if (data.editing == todo) {
        classes = classes + "editing"
        input(classes = "edit") {
          id = "todoEdit"
          name = "todoName"
          value = todo.title

          onEnter(
            "action" to "save-todo",
            "todo" to todo.dataId
          )
          onChange(
            "action" to "save-todo",
            "todo" to todo.dataId
          )
        }
        script {
          unsafe {
            +"""
              requestAnimationFrame(() => {
                todoEdit.focus();
              });
            """.trimIndent()
          }
        }
      } else {
        if (todo.completed) {
          classes = classes + "completed"
        }
        div(classes = "view") {
          input(classes = "toggle") {
            type = InputType.checkBox
            checked = todo.completed

            onClick(
              "action" to "toggle-todo",
              "todo" to todo.dataId
            )
          }
          label(classes = "todo-content") {
            onDoubleClick(
              "action" to "edit-todo",
              "todo" to todo.dataId
            )

            +todo.title
          }
          button(classes = "destroy") {
            onClick(
              "action" to "delete-todo",
              "todo" to todo.dataId
            )
          }
        }
      }
    }
  }
}
