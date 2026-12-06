
package com.traceiq.api.codebase.model;

import java.util.List;

public record JavaFileMetadata(
        String filePath,
        String packageName,
        List<String> classNames,
        List<String> imports,
        List<MethodMetadata> methods
) {
}
