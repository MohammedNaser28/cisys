/*
 * Eclipse Public License - v 2.0
 *
 *   THE ACCOMPANYING PROGRAM IS PROVIDED UNDER THE TERMS OF THIS ECLIPSE
 *   PUBLIC LICENSE ("AGREEMENT"). ANY USE, REPRODUCTION OR DISTRIBUTION
 *   OF THE PROGRAM CONSTITUTES RECIPIENT'S ACCEPTANCE OF THIS AGREEMENT.
 */

package ai.mnemosyne.cisys;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

/** Runs one real build through the container runtime. */
@QuarkusTest
@EnabledIfEnvironmentVariable(named = "CISYS_RUNNER_SMOKE", matches = "true")
class RunnerSmokeTest {
  // Podman lists the image by its full name, Docker by the short one.
  static final java.util.List<String> IMAGES =
      java.util.List.of("alpine:3.23", "docker.io/library/alpine:3.23");
  static final String WORKFLOW =
      """
      name: smoke
      container: alpine:3.23
      environment:
        - name: GREETING
          value: hello
      jobs:
        - job: Smoke
          steps:
            - name: Echo
              run: echo "smoke-$GREETING"
            - name: Checkout
              run: test -f README
      """;

  @Inject BuildRunner runner;
  @Inject BuildLogs logs;
  @Inject RepositoryMirror mirrors;

  @TempDir Path root;

  @AfterEach
  void tearDown() {
    QuarkusTransaction.requiringNew()
        .run(() -> {
          Build.deleteAll();
          ProjectMember.deleteAll();
          Project.deleteAll();
          for (String name : IMAGES) {
            AllowedImage.deleteById(name);
          }
          Settings s = Settings.findById(1L);
          if (s != null) {
            s.mirrorManualBuilds = false;
          }
        });
    mirrors.deleteAll();
  }

  @Test
  void workflowBuildPasses() throws Exception {
    Path repository = repository();
    // Manual builds check out from the mirror, which accepts the test's file: URL.
    QuarkusTransaction.requiringNew()
        .run(() -> {
          Settings s = Settings.findById(1L);
          if (s == null) {
            s = new Settings();
            s.persist();
          }
          s.mirrorManualBuilds = true;
          for (String name : IMAGES) {
            if (AllowedImage.findById(name) == null) {
              AllowedImage i = new AllowedImage();
              i.name = name;
              i.persist();
            }
          }
        });
    String url = repository.toUri().toString();
    Long project =
        QuarkusTransaction.requiringNew()
            .call(() -> {
              Project p = new Project();
              p.name = "smoke";
              p.repositoryUrl = url;
              p.ownerSubject = "test";
              p.persist();
              ProjectMember m = new ProjectMember();
              m.projectId = p.id;
              m.subject = p.ownerSubject;
              m.role = ProjectMember.TeamRole.LEAD;
              m.createdAt = Instant.now();
              m.persist();
              return p.id;
            });
    Build created = runner.submit(project, "test", url, new BuildResource.RunRequest("main", null));
    runner.dispatch();
    // The first run pulls the image and installs the build tools.
    long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(10);
    while (System.nanoTime() < deadline) {
      Build b = QuarkusTransaction.requiringNew().call(() -> Build.findById(created.id));
      if (!(b.status == Build.Status.RUNNING || b.status == Build.Status.QUEUED)) {
        String log = logs.readAll(b.id);
        assertEquals(Build.Status.PASSED, b.status, log);
        assertEquals(Integer.valueOf(0), b.exitCode, log);
        assertNotNull(b.revision);
        assertTrue(log.contains("smoke-hello"), log);
        return;
      }
      Thread.sleep(1000);
    }
    fail("Build did not finish within ten minutes");
  }

  Path repository() throws Exception {
    Path bare = root.resolve("smoke.git");
    try (Git ignored =
        Git.init().setBare(true).setInitialBranch("main").setDirectory(bare.toFile()).call()) {
      // Created bare so the mirror can fetch it.
    }
    Path work = root.resolve("work");
    try (Git git =
        Git.cloneRepository().setURI(bare.toUri().toString()).setDirectory(work.toFile()).call()) {
      Files.writeString(work.resolve("README"), "smoke\n");
      Path workflow = work.resolve(Workflow.PATH);
      Files.createDirectories(workflow.getParent());
      Files.writeString(workflow, WORKFLOW);
      git.add().addFilepattern(".").call();
      git.commit()
          .setMessage("smoke")
          .setAuthor("tester", "t@example.com")
          .setCommitter("tester", "t@example.com")
          .call();
      git.push().setRemote("origin").add("HEAD:refs/heads/main").call();
    }
    return bare;
  }
}
