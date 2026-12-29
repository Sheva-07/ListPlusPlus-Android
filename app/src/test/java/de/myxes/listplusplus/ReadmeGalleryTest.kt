package de.myxes.listplusplus

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File

/** The READMEs show the reference images of the screenshot tests, and they show all of them. */
class ReadmeGalleryTest {
    private val project = File("..").canonicalFile
    private val images = File(project, "app/src/screenshotTestDefaultDebug/reference").walk()
        .filter { it.extension == "png" }
        .map { it.relativeTo(project).invariantSeparatorsPath }
        .toSortedSet()

    @ParameterizedTest
    @ValueSource(strings = ["README.md", "README.en.md"])
    fun everyViewIsShownOnce(readme: String) {
        val shown = Regex("""app/src/screenshotTest[^)\s"]+\.png""").findAll(File(project, readme).readText())
            .map { it.value }.sorted().toList()
        assertEquals(images.joinToString("\n"), shown.joinToString("\n"))
    }

    /** An image that stays behind when its test is renamed or removed would never be compared again. */
    @Test fun everyImageBelongsToATest() {
        val tests = File("src/screenshotTest").walk().filter { it.extension == "kt" }
            .flatMap { file -> Regex("""@PreviewTest\s+(?:@.*\s+)*fun (\w+)""").findAll(file.readText()).map { it.groupValues[1] } }
            .sorted().toList()
        assertEquals(tests, images.map { File(it).name.substringBefore('_') }.sorted())
    }
}
