package org.javastro.app.registry;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import org.ivoa.dm.tool.Tool;
import org.junit.jupiter.api.*;

import java.util.List;

import static io.smallrye.common.constraint.Assert.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@QuarkusTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class AppRegistryResourceTest {

    @Inject
    EntityManager em;

    @Inject
    AppRegistryResource appRegistryResource;

    public static final String TEST_USER = "testuser";
    public static final String TEST_READER_ROLE = "ivoa/app-registry/viewer";
    public static final String TEST_WRITER_ROLE = "ivoa/app-registry/maintainer";

    //400 Bad Request currently. Use TestResource OR the ExecutionDM test data if/when exposed rather than the simple Tool instances below.
    //TestResource testResource = new TestResource();

    //ToolImage baseImage = testResource.createBaseImage();
    //ToolImage image = testResource.createImage(baseImage);
    //Tool tool = testResource.createTool(image);

    //TODO Temporary test data until the model issues are resolved (then use the full example from ExecutionDM).
    Tool t1 = Tool.createTool(builder -> {
        builder.tool_id = "test-tool-1";
        builder.version = "1.0";
        builder.command = List.of("my-command");
    });

    Tool t2 = Tool.createTool(builder -> {
        builder.tool_id = "test-tool-2";
        builder.version = "1.1";
        builder.command = List.of("other-command");
    });

    @BeforeEach
    @AfterAll
    @Transactional
    public void clearDatabase() {
        em.createQuery("DELETE FROM Tool").executeUpdate();
    }

    @Test
    @DisplayName("Check that and empty database returns a robust response.")
    @TestSecurity(user = TEST_USER, roles = {TEST_READER_ROLE})
    public void testEmptyDatabase() {
        var response = appRegistryResource.getAllTools(null, null);
        assert response.getStatus() == Response.Status.OK.getStatusCode();
        assertInstanceOf(List.class, response.getEntity());

        List<?> tools = (List<?>) response.getEntity();
        assertTrue(tools.isEmpty());
    }

    @Test
    @DisplayName("Check that the database can be populated with test data.")
    @TestSecurity(user = TEST_USER, roles = {TEST_WRITER_ROLE})
    public void testDatabasePopulation() {
        try (var response = appRegistryResource.addTool(t1)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.CREATED.getStatusCode();
        }
    }

    @Test
    @DisplayName("Check that the database successfully retrieves test data.")
    @TestSecurity(user = TEST_USER, roles = {TEST_WRITER_ROLE})
    public void testDatabasePopulationAndRetrieval() {
        try (var response = appRegistryResource.addTool(t1);
             var response2 = appRegistryResource.addTool(t2)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.CREATED.getStatusCode();
            System.out.println(response2.getStatus());
            assert response2.getStatus() == Response.Status.CREATED.getStatusCode();

            var retrievalRes = appRegistryResource.getAllTools(null, null);
            assertInstanceOf(List.class, retrievalRes.getEntity());
            List<?> tools = (List<?>) retrievalRes.getEntity();
            assertEquals(2, tools.size());
        }
    }

    @Test
    @DisplayName("Check that the database can be populated with test data and retrieved by toolId.")
    @TestSecurity(user = TEST_USER, roles = {TEST_WRITER_ROLE})
    public void testDatabasePopulationAndRetrievalByToolId() {
        try (var response = appRegistryResource.addTool(t1);
             var response2 = appRegistryResource.addTool(t2)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.CREATED.getStatusCode();
            System.out.println(response2.getStatus());
            assert response2.getStatus() == Response.Status.CREATED.getStatusCode();

            var retrievalRes = appRegistryResource.getToolById(t1.getTool_id());
            assertInstanceOf(Tool.class, retrievalRes.getEntity());
            Tool tool = (Tool) retrievalRes.getEntity();
            assertEquals(t1.getTool_id(), tool.getTool_id());
        }
    }

    @Test
    @DisplayName("Test adding the same Tool instance twice")
    @TestSecurity(user = TEST_USER, roles = {TEST_WRITER_ROLE})
    public void testAddDuplicateTool() {
        try (var response = appRegistryResource.addTool(t1)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.CREATED.getStatusCode();
        }
        try (var response = appRegistryResource.addTool(t1)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.CONFLICT.getStatusCode();
        }
    }

    @Test
    @DisplayName("Test deleting of a Tool instance from the database")
    @TestSecurity(user = TEST_USER, roles = {TEST_WRITER_ROLE})
    public void testDeleteTool() {
        try (var response = appRegistryResource.addTool(t1)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.CREATED.getStatusCode();

            try (var deletionRes = appRegistryResource.deleteTool(t1.getTool_id())) {
                assert deletionRes.getStatus() == Response.Status.NO_CONTENT.getStatusCode();
            }
        }
    }

    @Test
    @DisplayName("Test deleting a non-existent Tool instance from the database")
    @TestSecurity(user = TEST_USER, roles = {TEST_WRITER_ROLE})
    public void testDeleteNonExistentTool() {
        try (var response = appRegistryResource.addTool(t1)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.CREATED.getStatusCode();

            try (var deletionRes = appRegistryResource.deleteTool("NON-EXISTENT-TOOL-ID")) {
                assert deletionRes.getStatus() == Response.Status.NOT_FOUND.getStatusCode();
            }
        }
    }

    @Test
    @DisplayName("Test updating of a Tool instance in the database")
    @TestSecurity(user = TEST_USER, roles = {TEST_WRITER_ROLE})
    public void testUpdateTool() {
        try (var response = appRegistryResource.addTool(t1)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.CREATED.getStatusCode();
        }
        t1.setVersion("1.2");
        try (var response = appRegistryResource.updateTool(t1.getTool_id(), t1)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.OK.getStatusCode();
        }
        try (var retrievalRes = appRegistryResource.getToolById(t1.getTool_id())) {
            assertInstanceOf(Tool.class, retrievalRes.getEntity());
            Tool tool = (Tool) retrievalRes.getEntity();
            assertEquals(t1.getTool_id(), tool.getTool_id());
            assertEquals("1.2", tool.getVersion());
        }
    }

    @Test
    @DisplayName("Test updating of a non-existent Tool instance in the database")
    @TestSecurity(user = TEST_USER, roles = {TEST_WRITER_ROLE})
    public void testUpdateNonExistentTool() {
        try (var response = appRegistryResource.updateTool(t1.getTool_id(), t1)) {
            System.out.println(response.getStatus());
            assert response.getStatus() == Response.Status.NOT_FOUND.getStatusCode();
        }
    }
}
