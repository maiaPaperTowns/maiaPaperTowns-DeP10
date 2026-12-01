package edu.depauw.dep10.ui;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.fife.ui.rsyntaxtextarea.TextEditorPane;

import edu.depauw.declan.Reporter;
import edu.depauw.dep10.assemble.Assembler;
import edu.depauw.dep10.assemble.Result;
import edu.depauw.dep10.driver.Driver;
import edu.depauw.dep10.driver.ErrorLog;
import edu.depauw.dep10.preprocess.Preprocessor;
import edu.depauw.dep10.preprocess.Sources;
import edu.depauw.dep10.simulator2.DebugController;
import edu.depauw.dep10.simulator2.Machine;
import edu.depauw.dep10.simulator2.PlainController;
import edu.depauw.dep10.simulator2.common.StoppableInputStream;
import edu.depauw.dep10.simulator2.dep10.Dep10Machine;
import edu.depauw.dep10.simulator2.pep10.Pep10Image;
import edu.depauw.dep10.simulator2.pep10.Pep10Machine;

public interface SourceType {
    int DEFAULT_STEP_LIMIT = 100000000; // TODO make this a setting

    default Result build(String source, OutputPanel symbols, OutputPanel object, TextEditorPane resTextArea) {
        var log = new ErrorLog();
        Sources sources = new Sources();

        loadOSHeader(sources, log);

        sources.addString(source);

        var preprocessor = new Preprocessor(log);
        Result result = null;

        if (log.noErrors()) {
            var lines = preprocessor.preprocess(sources);
            var assembler = new Assembler(log);
            result = assembler.assemble(lines); // TODO include map from line numbers to addresses (what about DeCLan?)

            symbols.setContent(result.getSymbols());
            object.setContent(result.toObjectFile());
            resTextArea.setText(result.getResultText());

            return result;
        } else {
            return Result.errors(log);
        }

        // TODO deal with errors; don't run on UI thread!
    }

    default void run(MainFrame frame) {
        var source = frame.source;
        var terminal = frame.terminal;
        var sp = frame.statePanel;

        terminal.clear();
        var input = openInput(frame);
        var machine = newMachine(frame, input);
        var image = newImage(frame);

        var plain = new PlainController(machine, image);
        frame.setController(new GuiController(machine, plain, null, input));

        plain.run(state -> {
            frame.setController(null);
            source.setStopped();
            sp.refresh();
        });
        sp.attach(plain.getState(), machine);
    }

    default void debug(MainFrame frame, List<Integer> breakpoints) {
        var terminal = frame.terminal;
        var sp = frame.statePanel;

        terminal.clear();
        var input = openInput(frame);
        var machine = newMachine(frame, input);
        var image = newImage(frame);

        var debug = new DebugController(machine, image);
        var control = new GuiController(machine, debug, debug, input);
        frame.setController(control);

        control.startDebug(frame, breakpoints);
        sp.attach(debug.getState(), machine);
        sp.refresh();
    }

    private StoppableInputStream openInput(MainFrame frame) {
        // Batch input comes from the batch tab; typed input comes from the terminal
        if (frame.batch.isActive()) {
            return null;
        }
        return new StoppableInputStream(frame.terminal.getInputStream());
    }

    private Machine newMachine(MainFrame frame, StoppableInputStream typed) {
        InputStream in = typed != null ? typed
                : new ByteArrayInputStream(frame.batch.getContent().getBytes(StandardCharsets.UTF_8));
        var out = new PrintStream(frame.terminal.getOutputStream(), true, StandardCharsets.ISO_8859_1);

        return frame.isFancy() ? new Dep10Machine(in, out, out) : new Pep10Machine(in, out, out);
    }

    private Pep10Image newImage(MainFrame frame) {
        var image = new Pep10Image();
        image.addString(frame.object.getContent());
        loadOSImage(image);
        return image;
    }

    void loadOSHeader(Sources sources, ErrorLog log);

    void loadOSImage(Pep10Image image);

    SourceType Pep10UserFull = new SourceType() {
        @Override
        public String toString() {
            return "Pep/10 User Code";
        }

        @Override
        public void loadOSHeader(Sources sources, ErrorLog log) {
            sources.addResource(Driver.FULL_OS_HEADER, log);
        }

        @Override
        public void loadOSImage(Pep10Image image) {
            image.addResource(Driver.FULL_OS_OBJECT);
        }
    };

    SourceType Pep10UserBare = new SourceType() {
        @Override
        public String toString() {
            return "Pep/10 Bare Metal";
        }

        @Override
        public void loadOSHeader(Sources sources, ErrorLog log) {
            sources.addResource(Driver.BARE_METAL_OS_HEADER, log);
        }

        @Override
        public void loadOSImage(Pep10Image image) {
            image.addResource(Driver.BARE_METAL_OS_OBJECT);
        }
    };

    SourceType Pep10System = new SourceType() {
        @Override
        public String toString() {
            return "Pep/10 System Code";
        }

        @Override
        public void loadOSHeader(Sources sources, ErrorLog log) {
            sources.addResource(Driver.STD_MACROS, log);
        }

        @Override
        public void loadOSImage(Pep10Image image) {
            // Do nothing
        }
    };

    SourceType DeCLan = new SourceType() {
        @Override
        public String toString() {
            return "DeCLan";
        }

        @Override
        public Result build(String source, OutputPanel listing, OutputPanel object, TextEditorPane resTextArea) {
            var err = new ByteArrayOutputStream();
            var reporter = new Reporter(new PrintStream(err, true));

            var pepSource = edu.depauw.declan.DeCLan.run(source, reporter);
            if (reporter.hadError()) {
                pepSource = err.toString(); // this is a cheat...
            }

            return SourceType.super.build(pepSource, listing, object, resTextArea);
        }

        @Override
        public void loadOSHeader(Sources sources, ErrorLog log) {
            sources.addResource(Driver.FULL_OS_HEADER, log);
        }

        @Override
        public void loadOSImage(Pep10Image image) {
            image.addResource(Driver.FULL_OS_OBJECT);
        }
    };
}
