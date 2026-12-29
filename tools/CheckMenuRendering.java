import com.sun.source.tree.ClassTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;

/** Run with `java tools/CheckMenuRendering.java` from the project root. No game classpath required. */
public class CheckMenuRendering extends TreeScanner<Void, String> {
   private static final String BASE = "ModernCodMenuScreen";
   private final String screen;
   private final List<String> setup = new ArrayList<>();
   private int renderCalls;

   private CheckMenuRendering(String screen) {
      this.screen = screen;
   }

   public static void main(String[] args) throws Exception {
      var required = new HashSet<>(Set.of(BASE, "PlayerMainGUI", "PlayerGameRoomGUI", "ImageSelectionScreen"));
      var compiler = ToolProvider.getSystemJavaCompiler();
      var diagnostics = new DiagnosticCollector<JavaFileObject>();
      try (var files = compiler.getStandardFileManager(diagnostics, null, null);
           var sources = Files.walk(Path.of("src/main/java/com/whitefood/moderncod"))) {
         var inputs = files.getJavaFileObjectsFromPaths(sources.filter(p -> p.toString().endsWith(".java")).toList());
         var task = (JavacTask)compiler.getTask(null, files, diagnostics, null, null, inputs);
         for (var unit : task.parse()) {
            for (var type : unit.getTypeDecls()) {
               if (!(type instanceof ClassTree cls)) continue;
               String name = cls.getSimpleName().toString();
               if (BASE.equals(name) || BASE.equals(String.valueOf(cls.getExtendsClause()))) {
                  required.remove(name);
                  var check = new CheckMenuRendering(name);
                  check.scan(cls, null);
                  if (BASE.equals(name) && (check.renderCalls != 1 || !check.setup.equals(List.of("addRenderableOnly", "initWidgets")))) {
                     throw new AssertionError("Expected one Screen.render call and one content registration before widgets");
                  }
               }
            }
         }
      }
      if (diagnostics.getDiagnostics().stream().anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR)) {
         throw new AssertionError(diagnostics.getDiagnostics());
      }
      if (!required.isEmpty()) throw new AssertionError("Missing menu or unexpected superclass: " + required);
   }

   @Override
   public Void visitMethod(MethodTree method, String ignored) {
      String name = method.getName().toString();
      if (name.equals("renderBackground") || name.equals("renderBlurredBackground")) {
         throw new AssertionError(screen + " should inherit Screen." + name);
      }
      return super.visitMethod(method, name);
   }

   @Override
   public Void visitMethodInvocation(MethodInvocationTree call, String method) {
      var target = call.getMethodSelect();
      String name = target instanceof MemberSelectTree m ? m.getIdentifier().toString() : target.toString();
      if (target instanceof MemberSelectTree m && !Set.of("this", "super").contains(m.getExpression().toString())
            && !name.equals("processBlurEffect")) {
         return super.visitMethodInvocation(call, method);
      }
      boolean base = BASE.equals(this.screen);
      boolean allowed = switch (name) {
         case "renderBackground", "renderBlurredBackground", "processBlurEffect", "renderContent", "rebuildWidgets" -> false;
         case "init" -> base && "super.init".equals(target.toString()) && "init".equals(method);
         case "render" -> base && "super.render".equals(target.toString()) && "render".equals(method);
         case "initWidgets" -> base && "init".equals(method);
         case "addRenderableOnly" -> base && "init".equals(method) && call.getArguments().size() == 1
            && call.getArguments().get(0) instanceof MemberReferenceTree ref && ref.getName().contentEquals("renderContent");
         case "addRenderableWidget", "addWidget" -> "initWidgets".equals(method);
         default -> true;
      };
      if (!allowed) throw new AssertionError(screen + "." + method + " should not call " + target);
      if (name.equals("render")) renderCalls++;
      if (name.equals("addRenderableOnly") || name.equals("initWidgets")) setup.add(name);
      return super.visitMethodInvocation(call, method);
   }
}
