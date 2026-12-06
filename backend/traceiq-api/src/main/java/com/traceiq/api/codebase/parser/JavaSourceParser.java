
package com.traceiq.api.codebase.parser;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.traceiq.api.codebase.model.JavaFileMetadata;
import com.traceiq.api.codebase.model.MethodMetadata;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class JavaSourceParser {

    public JavaFileMetadata parse(Path filePath)
            throws IOException {

        String source = Files.readString(filePath);

        ParserConfiguration configuration =
                new ParserConfiguration()
                        .setLanguageLevel(
                                ParserConfiguration.LanguageLevel.JAVA_21
                        );

        JavaParser parser = new JavaParser(configuration);

        ParseResult<CompilationUnit> result =
                parser.parse(source);

        if (!result.isSuccessful()
                || result.getResult().isEmpty()) {

            throw new IOException(
                    "Unable to parse Java file: " + filePath
            );
        }

        CompilationUnit unit = result.getResult().get();

        String packageName = unit.getPackageDeclaration()
                .map(p -> p.getNameAsString())
                .orElse("");

        List<String> imports = unit.getImports()
                .stream()
                .map(i -> i.toString().trim())
                .toList();

        List<String> classNames = new ArrayList<>();

        List<MethodMetadata> methods = new ArrayList<>();

        for (TypeDeclaration<?> type :
                unit.findAll(TypeDeclaration.class)) {

            String className = type.getNameAsString();

            classNames.add(className);

            for (MethodDeclaration method : type.getMethods()) {

                int startLine = method.getBegin()
                        .map(position -> position.line)
                        .orElse(-1);

                int endLine = method.getEnd()
                        .map(position -> position.line)
                        .orElse(-1);

                List<String> annotations =
                        method.getAnnotations()
                                .stream()
                                .map(Object::toString)
                                .toList();

                List<String> methodCalls =
                        method.findAll(MethodCallExpr.class)
                                .stream()
                                .map(Object::toString)
                                .toList();

                String methodSource = source.lines()
                        .skip(Math.max(0, startLine - 1))
                        .limit(Math.max(0,
                                endLine - startLine + 1))
                        .collect(
                                java.util.stream.Collectors
                                        .joining("\n")
                        );

                methods.add(new MethodMetadata(
                        className,
                        method.getNameAsString(),
                        method.getSignature().asString(),
                        method.getTypeAsString(),
                        startLine,
                        endLine,
                        annotations,
                        methodCalls,
                        methodSource
                ));
            }
        }

        return new JavaFileMetadata(
                filePath.toString(),
                packageName,
                List.copyOf(classNames),
                imports,
                List.copyOf(methods)
        );
    }
}
