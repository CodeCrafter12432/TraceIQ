
package com.traceiq.api.codebase.model;

import java.util.List;
import java.util.Map;

public record RepositoryIndex(
        String projectRoot,
        int totalFiles,
        int indexedFiles,
        int totalMethods,
        Map<String, List<JavaFileMetadata>> classes,
        List<String> failedFiles
) {
}
