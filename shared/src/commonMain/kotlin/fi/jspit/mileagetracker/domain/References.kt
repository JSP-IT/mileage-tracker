package fi.jspit.mileagetracker.domain

/** What a customer or a project is in the application that owns it, such as "project-management" and "project:5". It never changes. */
data class SourceId(
    val app: String,
    val id: String,
) {
    /** As it is in a CSV file: project-management/project:5. */
    override fun toString(): String = "$app/$id"

    companion object {
        val APP = Regex("[a-z0-9-]{1,40}")
        val ID = Regex("[A-Za-z0-9_.:-]{1,80}")

        fun parse(text: String): SourceId? {
            val source = SourceId(text.substringBefore('/'), text.substringAfter('/', ""))
            return source.takeIf { APP.matches(it.app) && ID.matches(it.id) }
        }
    }
}

/** A customer or a project by its name. A journey keeps a copy, so a later name does not change what was recorded. */
data class Reference(
    val source: SourceId,
    val name: String,
    /** Only projects have one, and not all of them. */
    val code: String = "",
) {
    val title: String get() = if (code.isEmpty()) name else "$code $name"
}

data class Project(
    val reference: Reference,
    /** The customer whose project it is. It can be missing from the list. */
    val customer: SourceId? = null,
)

/** The customers and projects that can be chosen for a journey. They come from a file, and belong to other applications. */
data class References(
    val customers: List<Reference> = emptyList(),
    val projects: List<Project> = emptyList(),
) {
    val isEmpty: Boolean get() = size == 0
    val size: Int get() = customers.size + projects.size

    fun customer(source: SourceId?): Reference? = customers.find { it.source == source }

    operator fun plus(other: References) = References(customers + other.customers, projects + other.projects)

    /** The same records, in any order. */
    fun hasTheSameAs(other: References): Boolean =
        customers.size == other.customers.size &&
            projects.size == other.projects.size &&
            customers.toSet() == other.customers.toSet() &&
            projects.toSet() == other.projects.toSet()
}

/** What adding a file to the list would do. Nothing is ever removed. */
data class ReferencePlan(
    val new: References,
    /** The ones that have another name, code or customer now. */
    val changed: References,
    val same: Int,
    /** The list would be longer than what a backup can have. */
    val tooMany: Boolean,
) {
    val toWrite: References get() = new + changed
}

fun planReferences(
    list: References,
    file: References,
): ReferencePlan {
    val customers = list.customers.associateBy { it.source }
    val projects = list.projects.associateBy { it.reference.source }
    val (knownCustomers, newCustomers) = file.customers.partition { it.source in customers }
    val (knownProjects, newProjects) = file.projects.partition { it.reference.source in projects }
    val changed =
        References(
            knownCustomers.filter { customers[it.source] != it },
            knownProjects.filter { projects[it.reference.source] != it },
        )
    return ReferencePlan(
        new = References(newCustomers, newProjects),
        changed = changed,
        same = knownCustomers.size + knownProjects.size - changed.size,
        tooMany = customers.size + newCustomers.size > Limits.REFERENCES || projects.size + newProjects.size > Limits.REFERENCES,
    )
}
