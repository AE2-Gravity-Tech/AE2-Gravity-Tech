package com.lumina.check;

import guideme.Guide;
import guideme.Guides;
import guideme.PageAnchor;
import guideme.color.SymbolicColor;
import guideme.compiler.PageCompiler;
import guideme.document.block.LytVisitor;
import guideme.document.flow.LytFlowContent;
import guideme.document.flow.LytFlowSpan;
import guideme.document.flow.LytFlowText;
import net.minecraft.client.Minecraft;

/** Our pages in AE2's guide: every one of them, in every language, as the guide reads it. */
final class GuidePages {
    private static final String FOLDER = "ae2guide/", OURS = "ae2_gvt";

    private GuidePages() {
    }

    private static Guide guide() {
        for (Guide each : Guides.getAll())
            if (each.getId().toString().equals("ae2:guide"))
                return each;
        throw new IllegalStateException("no guide of AE2's: " + Guides.getAll());
    }

    static void open(String page) {
        System.out.println("look: page " + page + " " + guideme.internal.GuideMEClient.openGuideAtAnchor(guide(), PageAnchor.parse(OURS + ":" + page + ".md")));
    }

    static void check(Minecraft mc) {
        Guide guide = guide();
        int[] counts = new int[2];
        // whether what is wrong is seen at all
        look(guide, PageCompiler.parse("none", "en_us", PageAnchor.parse(OURS + ":none.md").pageId(), "<ItemLink id=\"ae2_gvt:none\" />\n\n<NoSuchTag />\n"), "on purpose", counts);
        if (counts[1] != 2)
            System.out.println("look: guide: two things are wrong on purpose, seen " + counts[1]);
        counts[1] = 0;
        mc.getResourceManager().listResources("ae2guide", id -> id.getNamespace().equals(OURS) && id.getPath().endsWith(".md")).forEach((id, file) -> {
            String path = id.getPath().substring(FOLDER.length()), language = "en_us";
            if (path.startsWith("_")) {
                language = path.substring(1, path.indexOf('/'));
                path = path.substring(path.indexOf('/') + 1);
            }
            counts[0]++;
            String where = language + " " + path;
            try (var in = file.open()) {
                look(guide, PageCompiler.parse(file.sourcePackId(), language, PageAnchor.parse(OURS + ":" + path).pageId(), in), where, counts);
            } catch (Exception e) {
                counts[1]++;
                System.out.println("look: guide " + where + ": " + e);
            }
        });
        System.out.println("look: guide pages " + counts[0] + ", wrong " + counts[1]);
    }

    private static void look(Guide guide, guideme.compiler.ParsedGuidePage parsed, String where, int[] counts) {
        PageCompiler.compile(guide, guide.getExtensions(), parsed).document().visit(new LytVisitor() {
            @Override
            public Result beforeFlowContent(LytFlowContent content) {
                if (content.getStyle().color() == SymbolicColor.ERROR_TEXT) {
                    counts[1]++;
                    System.out.println("look: guide " + where + ": " + words(content).replace('\n', ' '));
                    return Result.SKIP_CHILDREN;
                }
                return Result.CONTINUE;
            }
        }, true);
    }

    private static String words(LytFlowContent of) {
        if (of instanceof LytFlowText text)
            return text.getText();
        StringBuilder out = new StringBuilder();
        if (of instanceof LytFlowSpan span)
            span.getChildren().forEach(each -> out.append(words(each)));
        return out.toString();
    }
}
