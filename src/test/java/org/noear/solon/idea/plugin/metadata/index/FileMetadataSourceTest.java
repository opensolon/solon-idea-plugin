package org.noear.solon.idea.plugin.metadata.index;

import com.intellij.core.CoreApplicationEnvironment;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.local.CoreLocalFileSystem;
import com.intellij.openapi.vfs.local.CoreLocalVirtualFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileMetadataSourceTest {

    @Test
    void shouldReopenMetadataWithoutSynchronousRefresh(@TempDir Path dir) throws IOException {
        Disposable scope = Disposer.newDisposable();
        try {
            var fs = new CoreLocalFileSystem() {
                int refreshes;

                @Override
                public VirtualFile refreshAndFindFileByPath(String path) {
                    refreshes++;
                    return super.refreshAndFindFileByPath(path);
                }
            };
            new CoreApplicationEnvironment(scope) {
                @Override
                protected CoreLocalFileSystem createLocalFileSystem() {
                    return fs;
                }
            };

            Path file = dir.resolve("solon-configuration-metadata.json");
            // Core VFS handles normally stay valid, even when their file disappears.
            VirtualFile stale = new CoreLocalVirtualFile(fs, file) {
                @Override
                public boolean isValid() {
                    return false;
                }
            };
            FileMetadataSource source = new FileMetadataSource(stale);
            assertFalse(source.tryReloadIfInvalid());
            assertSame(stale, source.getSource());

            Files.writeString(file, "{\"properties\":[{\"name\":\"demo.port\"}]}");
            assertTrue(source.tryReloadIfInvalid());
            assertEquals(stale.getUrl(), source.getSource().getUrl());
            assertEquals("demo.port", source.getContent().getProperties().getFirst().getName());
            assertFalse(source.tryReloadIfInvalid());
            assertEquals(0, fs.refreshes, "Metadata lookup may run under a read lock");
        } finally {
            Disposer.dispose(scope);
        }
    }
}
