package de.jlo.talendcomp.command;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Arrays;
import java.util.List;

import org.apache.commons.exec.OS;
import org.junit.Test;

public class TestProcessHelper {
	
	@Test
	public void testProcessHelper() throws Exception {
		int lines = 20;
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcess");
		h.addToCommandLine(lines);
		h.setEnvironmentVariable("MY_VARIABLE", "DUMMY_VALUE");
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		h.execute();
		int countStd = 0;
		int countErr = 0;
		System.out.println("TEST: Process started");
		Thread.sleep(5000l); // simulate the delay to make the resources available working with the outputs
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				System.out.println("STD: " + h.getStdCurrentOutLine());
				countStd++;
			}
			if (h.hasCurrentErrLine()) {
				System.out.println("ERR: " + h.getErrCurrentOutLine());
				countErr++;
			}
		}
		System.out.println("TEST: Process ended");
		System.out.println("TEST: count std lines received: " + h.getCountReceivedStdLines() + " count err lines received: " + h.getCountReceivedErrLines());
		assertEquals("Std Out line count wrong", lines + 2, countStd);
		assertEquals("Err Out line count wrong", lines, countErr);
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertEquals("Exit code wrong", 2, exitCode);
	}

	@Test
	public void testProcessHelperListener() throws Exception {
		int lines = 20;
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcess");
		h.addToCommandLine(lines);
		h.setEnvironmentVariable("MY_VARIABLE", "DUMMY_VALUE");
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		int countStd = 0;
		int countErr = 0;
		OutputListener l = new OutputListener() {
			
			private int countInfoLines = 0;
			private int countErrorLines = 0;	
			
			@Override
			public void info(String message) {
				System.out.println("STD: " + message);
				countInfoLines++;
			}
			
			@Override
			public void error(String message) {
				System.out.println("ERR: " + message);
				countErrorLines++;
			}
			
			@Override
			public int countInfoLines() {
				return countInfoLines;
			}
			
			@Override
			public int countErrorLines() {
				return countErrorLines;
			}
			
		};
		h.setListener(l);
		h.execute();
		System.out.println("TEST: Process started");
		Thread.sleep(5000l); // simulate the delay to make the resources available working with the outputs
		while (h.next()) {
		}
		countStd = l.countInfoLines();
		countErr = l.countErrorLines();
		System.out.println("TEST: Process ended");
		System.out.println("TEST: count std lines received: " + h.getCountReceivedStdLines() + " count err lines received: " + h.getCountReceivedErrLines());
		assertEquals("Std Out line count wrong", lines + 2, countStd);
		assertEquals("Err Out line count wrong", lines, countErr);
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertEquals("Exit code wrong", 2, exitCode);
	}

	@Test
	public void testProcessHelperEnv() throws Exception {
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcessEnv");
		h.setEnvironmentVariable("MY_VAR", "DUMMY");
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		h.execute();
		System.out.println("TEST: Process started");
		String expectedEnv = "MY_VAR=DUMMY";
		boolean found = false;
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				String s = h.getStdCurrentOutLine();
				System.out.println(s);
				if (expectedEnv.equals(s)) {
					found = true;
				}
				
			}
		}
		System.out.println("TEST: Process ended");
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertEquals("Exit code wrong", 0, exitCode);
		assertTrue("Env variable not found in output", found);
	}
	
	@Test
	public void testProcessHelperErrorOutputDetect() throws Exception {
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcess");
		h.setEnvironmentVariable("MY_VAR", "DUMMY");
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		h.setErrorDetectionString("fail");
		h.execute();
		System.out.println("TEST: Process started");
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				String s = h.getStdCurrentOutLine();
				System.out.println(s);
			}
		}
		System.out.println("TEST: Process ended");
		int exitCode = h.getExitCode();
		boolean errorDetected = h.isErrorDetectedByOutput();
		System.out.println("TEST: Exit code: " + exitCode);
		System.out.println("Error detected line: " + h.getErrorLineDetected());
		assertEquals("Exit code wrong", 2, exitCode);
		assertTrue("Error output not detected", errorDetected);
	}

	@Test
	public void testProcessHelperWrongCommand() throws Exception {
		ProcessHelper h = new ProcessHelper();
		h.setSingleLineCommand("xxx /c echo HELLO");
		try {
			h.execute();
		} catch (Exception e) {
			if (e.getMessage().contains("Execution failed (Exit value: -559038737)")) {
				assertTrue(true);
			} else {
				assertTrue("wrong error message", false);
			}
			return;
		}
		assertTrue("Failed to detect wrong command", false);
	}

	@Test
	public void testProcessHelperHello() throws Exception {
		ProcessHelper h = new ProcessHelper();
		h.setSendErrOutputToStdOut(true);
		if (OS.isFamilyWindows()) {
			h.setSingleLineCommand("cmd /c echo HELLO");
		} else {
			h.addToCommandLine("ls");
		}
		h.execute();
		int countStd = 0;
		System.out.println("TEST: Process started");
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				System.out.println("STD: " + h.getStdCurrentOutLine());
				countStd++;
			}
		}
		System.out.println("TEST: Process ended");
		System.out.println("TEST: count std lines received: " + h.getCountReceivedStdLines() + " count err lines received: " + h.getCountReceivedErrLines());
		assertTrue("Std Out line count wrong", countStd > 0);
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertEquals("Exit code wrong", 0, exitCode);
	}

	@Test
	public void testProcessHelperPrintPath() throws Exception {
		ProcessHelper h = new ProcessHelper();
		h.setSendErrOutputToStdOut(true);
		if (OS.isFamilyWindows()) {
			h.setSingleLineCommand("cmd /c echo %PATH%");
		} else {
			h.setSingleLineCommand("bash -c \"echo $PATH\"");
		}
		h.execute();
		int countStd = 0;
		System.out.println("TEST: Process started");
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				System.out.println(h.getStdCurrentOutLine());
				countStd++;
			}
		}
		System.out.println("TEST: Process ended");
		System.out.println("TEST: count std lines received: " + h.getCountReceivedStdLines() + " count err lines received: " + h.getCountReceivedErrLines());
		assertTrue("Std Out line count wrong", countStd > 0);
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertEquals("Exit code wrong", 0, exitCode);
	}

	@Test
	public void testProcessHelperErrToStd() throws Exception {
		int lines = 20;
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcess");
		h.addToCommandLine(lines);
		h.setSendErrOutputToStdOut(true);
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		h.execute();
		int countStd = 0;
		int countErr = 0;
		System.out.println("TEST: Process started");
		Thread.sleep(1l); // simulate the delay to make the resources available working with the outputs
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				System.out.println("STD: " + h.getStdCurrentOutLine());
				countStd++;
			}
			if (h.hasCurrentErrLine()) {
				System.out.println("ERR: " + h.getErrCurrentOutLine());
				countErr++;
			}
		}
		System.out.println("TEST: Process ended");
		System.out.println("TEST: count std lines received: " + h.getCountReceivedStdLines() + " count err lines received: " + h.getCountReceivedErrLines());
		assertEquals("Std Out line count wrong", (lines * 2) + 2, countStd);
		assertEquals("Err Out line count wrong", 0, countErr);
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertEquals("Exit code wrong", 2, exitCode);
	}

	@Test
	public void testProcessHelperMaxRuntime() throws Exception {
		int lines = 100;
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcess");
		h.addToCommandLine(lines);
		h.setSendErrOutputToStdOut(true);
		h.setMaxProcessRuntimeSec(1);
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		h.execute();
		System.out.println("TEST: Process started");
		Thread.sleep(1l); // simulate the delay to make the resources available working with the outputs
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				System.out.println("STD: " + h.getStdCurrentOutLine());
			}
			if (h.hasCurrentErrLine()) {
				System.out.println("ERR: " + h.getErrCurrentOutLine());
			}
		}
		System.out.println("TEST: Process ended");
		System.out.println("TEST: count std lines received: " + h.getCountReceivedStdLines() + " count err lines received: " + h.getCountReceivedErrLines());
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertTrue("Exit code wrong", exitCode > 0);
		assertTrue("Killed detection wrong", h.killed());
	}

	@Test
	public void testProcessHelperCheckSuccessfull() throws Exception {
		int lines = 1;
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcess");
		h.addToCommandLine(lines);
		h.setSendErrOutputToStdOut(true);
		h.setDefaultOkExitCode(2);
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		h.execute();
		System.out.println("TEST: Process started. user.dir=" + System.getProperty("user.dir"));
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				System.out.println("STD: " + h.getStdCurrentOutLine());
			}
			if (h.hasCurrentErrLine()) {
				System.out.println("ERR: " + h.getErrCurrentOutLine());
			}
		}
		System.out.println("TEST: Process ended");
		System.out.println("TEST: count std lines received: " + h.getCountReceivedStdLines() + " count err lines received: " + h.getCountReceivedErrLines());
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertEquals("Exit code wrong", 2, exitCode);
		assertTrue("Exit code not match default ok code", h.successful());
		assertTrue("Killed detection wrong", h.killed() == false);
	}

	@Test
	public void testProcessHelperSilent1() throws Exception {
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcessSilent");
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		h.execute();
		int countStd = 0;
		int countErr = 0;
		System.out.println("TEST: Process started");
		Thread.sleep(1l); // simulate the delay to make the resources available working with the outputs
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				System.out.println("STD: " + h.getStdCurrentOutLine());
				countStd++;
			}
			if (h.hasCurrentErrLine()) {
				System.out.println("ERR: " + h.getErrCurrentOutLine());
				countErr++;
			}
		}
		System.out.println("TEST: Process ended");
		System.out.println("TEST: count std lines received: " + h.getCountReceivedStdLines() + " count err lines received: " + h.getCountReceivedErrLines());
		assertEquals("Std Out line count wrong", 0, countStd);
		assertEquals("Err Out line count wrong", 0, countErr);
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertEquals("Exit code wrong", 0, exitCode);
	}
	
	@Test
	public void testProcessHelperSilent2() throws Exception {
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcessSilent");
		h.addToCommandLine(5000);
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		h.execute();
		int countStd = 0;
		int countErr = 0;
		System.out.println("TEST: Process started");
		Thread.sleep(1l); // simulate the delay to make the resources available working with the outputs
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				System.out.println("STD: " + h.getStdCurrentOutLine());
				countStd++;
			}
			if (h.hasCurrentErrLine()) {
				System.out.println("ERR: " + h.getErrCurrentOutLine());
				countErr++;
			}
		}
		System.out.println("TEST: Process ended");
		System.out.println("TEST: count std lines received: " + h.getCountReceivedStdLines() + " count err lines received: " + h.getCountReceivedErrLines());
		assertEquals("Std Out line count wrong", 0, countStd);
		assertEquals("Err Out line count wrong", 0, countErr);
		int exitCode = h.getExitCode();
		System.out.println("TEST: Exit code: " + exitCode);
		assertEquals("Exit code wrong", 0, exitCode);
	}

	@Test
	public void testHandoverParameters() throws Exception, IOException {
		String filePath = null;
		if (OS.isFamilyUnix()) {
			String script = "while [ $# -gt 0 ]\n"
					+ "do\n"
					+ "    echo $1\n"
					+ "    shift\n"
					+ "done";
			filePath = "/tmp/test.sh";
			Files.write(java.nio.file.Paths.get(filePath), script.getBytes("UTF-8"), StandardOpenOption.CREATE);
			Files.setPosixFilePermissions(java.nio.file.Paths.get(filePath),  java.nio.file.attribute.PosixFilePermissions.fromString("rwxr--r--"));
		} else {
			String script = ":Loop\r\n"
					+ "IF [%1]==[] GOTO Continue\r\n"
					+ "    @ECHO %1\r\n"
					+ "SHIFT\r\n"
					+ "GOTO Loop\r\n"
					+ ":Continue";
			filePath = "c:\\temp\\test.cmd";
			Files.write(java.nio.file.Paths.get(filePath), script.getBytes("UTF-8"), StandardOpenOption.CREATE);
		}
		System.out.println("Start Process...");
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine(filePath);
		h.addToCommandLine("\"param_key1=param_value1\"");
		h.addToCommandLine("\"param_key2=param_value 2\"");
		h.execute();
		int countStd = 0;
		System.out.println("Get output...");
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				String line = h.getStdCurrentOutLine();
				if (line.startsWith("\"param_")) {
					System.out.println(line);
					countStd++;
				}
			}
		}
		assertEquals("wrong number arguments", 2, countStd);
	}

	@Test
	public void testSplitCommandLine() {
		assertEquals(Arrays.asList("ls", "-l"), ProcessHelper.splitCommandLine("  ls   -l "));
		assertEquals(Arrays.asList("sh", "-c", "echo a b | wc -w"), ProcessHelper.splitCommandLine("sh -c \"echo a b | wc -w\""));
		assertEquals(Arrays.asList("ls", "/data/my files"), ProcessHelper.splitCommandLine("ls '/data/my files'"));
		assertEquals(Arrays.asList("echo", "it's"), ProcessHelper.splitCommandLine("echo \"it's\""));
		assertEquals(Arrays.asList("x", "a=b c", ""), ProcessHelper.splitCommandLine("x a=\"b c\" \"\""));
		assertEquals(Arrays.asList("cmd", "/c", "dir", "C:\\temp"), ProcessHelper.splitCommandLine("cmd /c dir C:\\temp"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void testSplitCommandLineUnbalancedQuotes() {
		ProcessHelper.splitCommandLine("sh -c \"echo a");
	}

	private static List<String> runAndCollect(ProcessHelper h) throws Exception {
		List<String> lines = new java.util.ArrayList<>();
		h.setSendErrOutputToStdOut(true);
		h.execute();
		while (h.next()) {
			if (h.hasCurrentStdLine()) {
				lines.add(h.getStdCurrentOutLine());
			}
		}
		return lines;
	}

	@Test
	public void testSingleLineShellCommandWithQuotes() throws Exception {
		if (OS.isFamilyWindows()) {
			return;
		}
		ProcessHelper h = new ProcessHelper();
		h.setSingleLineCommand("sh -c \"echo a b | wc -w\"");
		List<String> lines = runAndCollect(h);
		assertEquals("Exit code wrong, output: " + lines, 0, h.getExitCode());
		assertEquals(1, lines.size());
		assertEquals("2", lines.get(0).trim());
	}

	@Test
	public void testSingleLineArgumentWithSpaces() throws Exception {
		if (OS.isFamilyWindows()) {
			return;
		}
		java.nio.file.Path dir = Files.createTempDirectory("tcommand test");
		Files.write(dir.resolve("my file.txt"), "content".getBytes("UTF-8"));
		ProcessHelper h = new ProcessHelper();
		h.setSingleLineCommand("cat '" + dir.resolve("my file.txt") + "'");
		List<String> lines = runAndCollect(h);
		assertEquals("Exit code wrong, output: " + lines, 0, h.getExitCode());
		assertEquals(Arrays.asList("content"), lines);
	}

	@Test
	public void testNextDoesNotBusyWait() throws Exception {
		ThreadMXBean bean = ManagementFactory.getThreadMXBean();
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("java");
		h.addToCommandLine("de.jlo.talendcomp.command.DummyProcessSilent");
		h.addToCommandLine(2000);
		h.setWorkDir(Utils.getNativeFilePath(System.getProperty("user.dir") + "/target/test-classes"));
		h.execute();
		long cpuStart = bean.getCurrentThreadCpuTime();
		long start = System.currentTimeMillis();
		int countTrue = 0;
		while (h.next()) {
			countTrue++;
		}
		long waitedMs = System.currentTimeMillis() - start;
		long cpuMs = (bean.getCurrentThreadCpuTime() - cpuStart) / 1000000l;
		System.out.println("TEST: waited " + waitedMs + " ms, cpu time " + cpuMs + " ms");
		assertEquals("next() returned true without a line", 0, countTrue);
		assertTrue("Did not wait for the process", waitedMs >= 1000);
		assertTrue("Busy waiting: cpu time " + cpuMs + " ms", cpuMs < 200);
		assertEquals(0, h.getExitCode());
	}

	@Test
	public void testStdinIsClosed() throws Exception {
		if (OS.isFamilyWindows()) {
			return;
		}
		ProcessHelper h = new ProcessHelper();
		h.setMaxProcessRuntimeSec(10);
		h.setSingleLineCommand("sh -c 'cat; read x; echo \"end:$?\"'");
		long start = System.currentTimeMillis();
		List<String> lines = runAndCollect(h);
		long ms = System.currentTimeMillis() - start;
		assertTrue("Process waited for input: " + ms + " ms", ms < 5000);
		assertTrue("Process was killed", h.killed() == false);
		assertEquals(0, h.getExitCode());
		assertEquals(Arrays.asList("end:1"), lines);
	}

	private static ProcessHelper runShell(String script, String errorDetectionString) throws Exception {
		ProcessHelper h = new ProcessHelper();
		h.addToCommandLine("sh").addToCommandLine("-c").addToCommandLine(script);
		h.setErrorDetectionString(errorDetectionString);
		h.execute();
		while (h.next()) {
		}
		h.getExitCode();
		return h;
	}

	@Test
	public void testErrorMessageOfDetection() throws Exception {
		if (OS.isFamilyWindows()) {
			return;
		}
		ProcessHelper h = runShell("echo ok; echo 'java.lang.Exception: x' >&2; echo '  at A.b' >&2; echo more", "Exception");
		assertTrue(h.isErrorDetectedByOutput());
		assertTrue(h.successful() == false);
		assertEquals("java.lang.Exception: x", h.getErrorLineDetected());
		// only the lines of the output with the match, separated by line breaks
		assertEquals("java.lang.Exception: x\n  at A.b", h.getErrorMessage());
	}

	@Test
	public void testErrorMessageOfDetectionTruncated() throws Exception {
		if (OS.isFamilyWindows()) {
			return;
		}
		ProcessHelper h = runShell("echo ERROR: start; i=1; while [ $i -le 30 ]; do echo line$i; i=$((i+1)); done", "ERROR:");
		String[] lines = h.getErrorMessage().split("\n");
		assertEquals(ProcessHelper.MAX_ERROR_MESSAGE_LINES + 1, lines.length);
		assertEquals("ERROR: start", lines[0]);
		assertEquals("line19", lines[ProcessHelper.MAX_ERROR_MESSAGE_LINES - 1]);
		assertEquals("...", lines[ProcessHelper.MAX_ERROR_MESSAGE_LINES]);
	}

	@Test
	public void testErrorDetectionDisabledByEmptyText() throws Exception {
		if (OS.isFamilyWindows()) {
			return;
		}
		for (String text : new String[] {"", "  ", null}) {
			ProcessHelper h = runShell("echo Exception; echo other >&2", text);
			assertTrue("detected with text [" + text + "]", h.isErrorDetectedByOutput() == false);
			assertTrue("not successful with text [" + text + "]", h.successful());
			assertEquals(null, h.getErrorMessage());
		}
	}

}