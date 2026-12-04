package org.sea9.java.jegs;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Stack;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.MappingJsonFactory;

/**
 * Process JSON data using the JsonParser from com.fasterxml.jackson.
 */
public class JsonProcessor {
	/**
	 * Runtime config for the JsonProcessor, parsed from command-line arguments.
	 */
	public static class Config {
		private static final String USAGE = 
				"JsonProcessor options:\n" +
				"   {-i FILE | --input-file=FILE}\n" +
				"   {-o FILE | --output-file=FILE}\n" +
				"   {-p PATH | --lookup-path=PATH}\n" +
				"   {-s | --do-not-skip}";

		private static final String OPT_EQ = "=";
		private static final String OPT_LD = "--";
		private static final String OPT_INP0 = "-i";
		private static final String OPT_INP1 = "--input-file=";
		private static final String OPT_OUT0 = "-o";
		private static final String OPT_OUT1 = "--output-file=";
		private static final String OPT_PTH0 = "-p";
		private static final String OPT_PTH1 = "--lookup-path=";
		private static final String OPT_SKP0 = "-s";
		private static final String OPT_SKP1 = "--do-not-skip";

		private String inFile;
		/**
		 * path of the input file.
		 */
		public String inputFile() {
			return inFile;
		}
		public void setInputFile(String file) {
			inFile = file;
		}

		private String outFile;
		/**
		 * path of the output file.
		 */
		public String outputFile() {
			return outFile;
		}
		public void setOutputFile(String file) {
			outFile = file;
		}

		private String[][] jsonPths;
		/**
		 * JSON paths of the items to lookup, traverse the entire input if null.
		 */
		public String[][] jsonPaths() {
			return jsonPths;
		}
		public void setJsonPaths(String[][] paths) {
			jsonPths = paths;
		}
		public void setJsonPath(String[] path) {
			List<String[]> lst;
			String[][] buf = {{}};
			if (this.jsonPths == null) {
				lst = new ArrayList<>();
			} else {
				lst = new ArrayList<>(Arrays.asList(this.jsonPths));
			}
			lst.add(path);
			jsonPths = lst.toArray(buf);
		}

		private boolean skipChild;
		/**
		 * skip processing of subtrees not in the lookup path, no effect if lookup is null.
		 */
		public boolean isSkipChild() {
			return skipChild;
		}
		public void shouldSkipChild(boolean skip) {
			skipChild = skip;
		}

		public Config() {
			skipChild = true;
		}

		public static final String usage() {
			return USAGE;
		}

		/**
		 * Parse the supplied command-line arguments into a `Config` object.
		 * @param args arguments from the command-line.
		 * @return the corresponding `Config` object.
		 */
		public static final Config parse(String[] args) {
			String key, str;
			int idx, len, cnt = 0;

			Config cfg = new Config();

			if (args.length < 1) {
				throw new RuntimeException(String.format("missing argument%n%s", usage()));
			}

			if (args.length < 2) {
				return cfg;
			}
			for (int i = 0; i < args.length; i ++) {
				len = args[i].length();
				idx = args[i].lastIndexOf(Config.OPT_EQ);
				key = (len >= 5 && args[i].startsWith(Config.OPT_LD) && idx >= 3 && idx < (len - 1)) ? args[i].substring(0, idx) : args[i];
				switch (key) {
					case Config.OPT_INP0:
						i ++;
						if (i >= args.length) throw new RuntimeException("missing input filename in the command-line arguments");
						cfg.inFile = args[i];
						cnt ++;
						break;
					case Config.OPT_INP1:
						cfg.inFile = args[i].substring(idx);
						cnt ++;
						break;
					case Config.OPT_OUT0:
						i ++;
						if (i >= args.length) throw new RuntimeException("missing output filename in the command-line arguments");
						cfg.outFile = args[i];
						cnt ++;
						break;
					case Config.OPT_OUT1:
						cfg.outFile = args[i].substring(idx);
						cnt ++;
						break;
					case Config.OPT_PTH0:
					case Config.OPT_PTH1:
						if (key.equals(Config.OPT_PTH0)) {
							i ++;
							if (i >= args.length) throw new RuntimeException("missing json lookup path in the command-line arguments");
							str = args[i];
						} else {
							str = args[i].substring(idx);
						}
						cfg.setJsonPath(str.split(JavaEgs.REGEX_COMMA));
						cnt ++;
						break;
					case Config.OPT_SKP0:
					case Config.OPT_SKP1:
						cfg.skipChild = false;
						cnt ++;
						break;
					default:
						throw new RuntimeException(String.format("unknown argument %s%n%s", args[i], usage()));
				}
			}
			if (cnt > 0) {
				return cfg;
			}
			return null;
		}
	}

	private static final String ERR_CGF_MISSING = "configuration missing";
	private static final String ERR_INPUT_MISSING = "input file path missing";
	private static final String ERR_JSON_ROOT = "expecting root to be an object";
	private static final String ERR_PATH_FORMAT = "invalid path format %s";
	private static final String ERR_INVALID_PATH = "invalid path %s %s";

	private static final String SBS = "[";
	private static final String SBE = "]";

	public static class Path {
		private static final String FORMAT0 = "%s[%d]";
		private static final String FORMAT1 = "%s[]";

		private String n;
		/**
		 * name of the path item.
		 */
		public String name() {
			return n;
		}

		private int i;
		/**
		 * index of the path item if it is part of an array.
		 * -1 means this path is referring to all elements inside the path item, which is an array.
		 * -2 means this is not an element of an array.
		 */
		public int index() {
			return i;
		}
		public int next() {
			if (i < -1) {
				throw new RuntimeException(String.format(ERR_INVALID_PATH, n, Integer.toString(i)));
			}
			i ++;
			return i;
		}

		private Path(String name, int index) {
			n = name;
			i = index;
		}

		@Override 
		public final String toString() {
			if (this.i >= 0) {
				return String.format(FORMAT0, this.n, this.i);
			} else if (this.i == -1) {
				return String.format(FORMAT1, this.n);
			} else {
				return this.n;
			}
		}

		@Override 
		public final boolean equals(Object o) {
			if (o instanceof Path) {
				return this.n.equals(((Path) o).n) && this.i == ((Path) o).i;
			} else if (o instanceof String) {
				Path oth = parse((String) o);
				return this.n.equals(oth.n) && this.i == oth.i;
			} else {
				return false;
			}
		}

		public static final Path parse(String str) {
			if (str == null) {
				return null;
			}

			int i0 = str.indexOf(SBS);
			int i1 = str.indexOf(SBE);
			if (i0 < 0 && i1 < 0) { // no '[' and ']'
				return new Path(str, -2); // non-array path
			} else if (i0 > 0 && i1 == (str.length()-1)) {
				String key = str.substring(0, i0);
				if (i0 == (i1-1)) {
					return new Path(key, -1); // "[]" means all items in the array
				} else {
					try {
						return new Path(key, Integer.parseInt(str.substring(i0+1, i1)));
					} catch (NumberFormatException e) {}
				}
			}
			throw new RuntimeException(String.format(ERR_PATH_FORMAT, str));
		}

		public static final Path instance(String name) {
			return new Path(name, -2);
		}
		public static final Path instance(String name, int index) {
			return new Path(name, index);
		}

		public static final String path(Collection<Path> coll) {
			if (coll.size() < 1) return JavaEgs.EMPTY;
			Iterator<Path> itr = coll.iterator();
			StringBuilder sb = new StringBuilder(itr.next().toString());
			for (; itr.hasNext();) {
				sb.append(JavaEgs.PERIOD).append(itr.next());
			}
			return sb.toString();
		}

		public static final String[] toArray(Collection<Path> coll) {
			if (coll == null) return null;
			String[] rst = new String[coll.size()];
			if (coll.size() < 1) return rst;
			int idx = 0;
			for (Iterator<Path> itr = coll.iterator(); itr.hasNext(); ) {
				rst[idx++] = itr.next().toString();
			}
			return rst;
		}

		@SuppressWarnings("null")
		public static final int match(Stack<Path> path, Path last, List<Path> lookup) {
			if ((path == null && last == null) || lookup == null) return 0;
			int p = (path == null) ? 0 : path.size();
			int k = lookup.size();
			int i;
			for (i = 0; i < p; i ++) {
				if (i >= k) break; // path has more items than lookup
				if (!path.get(i).name().equals(lookup.get(i).name())) break; // use "not equal" + break to ensure the mathcing is consecutive
				if (lookup.get(i).index() != -1) {
					if (path.get(i).index() != lookup.get(i).index()) break;
				} else {
					if (path.get(i).index() < -1) break;
				}
			}

			// if the loop break early because of 1) not matching half way, or 2) path has more items than lookup,
			// there is no point to process the additional 'last' node
			if (last != null && i == p && i < k) {
				p ++;
				if (last.name().equals(lookup.get(i).name())) {
					if (lookup.get(i).index() != -1) {
						if (last.index() == lookup.get(i).index()) {
							i ++;
						}
					} else {
						if (last.index() >= -1) {
							i ++;
						}
					}
				}
			}

			if (i <= 0) {
				return 0; // not match at all
			} else if (p > k) {
				return 3; // already matched, but the path is a deeper node
			} else if (i < k) {
				return 1; // ontract
			} else {
				return 2; // matched
			}
		}
	}

	/**
	 * The functional interface to invoke on JSON elements received during parsing.
	 */
	public interface Action {
		/**
		 * The abstract function in the Action functional interface.
		 * @param lookupIndex    index of the looked-up element.
		 * @param lookupSequence number of the match sets.
		 * @param tokenType      type of the current json node being parsed.
		 * @param tokenName      name of the current json node being parsed.
		 * @param tokenPath      path (in terms of token names) of the current json node from root.
		 * @param lookupMatched  target json item reached if true.
		 * @param value          value of the current json node.
		 * @param out            stream to write the processed output to.
		 */
		public void exec(
			int lookupIndex,
			int lookupSequence,
			JsonToken tokenType,
			String tokenName,
			String[] tokenPath,
			boolean lookupMatched,
			Object value,
			PrintStream out
		);
	}

	/**
	 * Process the given JSON data traversed by the given JsonParser.
	 * @param parser  parser to traverse the given JSON data.
	 * @param out     stream to write processed output to.
	 * @param lookups JSON paths of the items to lookup, traverse the entire JSON data if null.
	 * @param skip    skip processing of subtrees not in the lookup path, no effect if lookup is null.
	 * @param action  action to be taken on JSON elements received during parsing.
	 * @throws JsonParseException
	 * @throws IOException
	 */
	@SuppressWarnings({ "null" })
	public static final void process(
		JsonParser parser,
		PrintStream out,
		String[][] lookups,
		boolean skip,
		Action action
	) throws JsonParseException, IOException {
		JsonToken token = parser.nextToken();
		if (token != JsonToken.START_OBJECT) {
			throw new RuntimeException(ERR_JSON_ROOT);
		}

		int idx, lookupCount = (lookups != null && lookups.length > 0) ? lookups.length : 0; // 'idx' - index of lookup paths (always < 'lookupCount')
		List<List<Path>> lookupPaths = new ArrayList<>(); // JSON paths of the items to lookup
		for (idx = 0; idx < lookupCount; idx ++) {
			List<Path> row = new ArrayList<>();
			for (String lk : lookups[idx]) {
				row.add(Path.parse(lk));
			}
			lookupPaths.add(row);
		}

		Stack<Path> currentPath = new Stack<>();

		int seq = 0; // 'seq' - sequence num of matched results
		boolean found = false; // flag to indicate at least a match has been found in one of the previous JSON node
		String currName;
		Path currPath;

		while (token != null) {
			boolean ontrack = false; // 'ontrack' means the current node is in one of the search path, but not reached the lookup target yet
			boolean matched = false; // 'matched' means at least 1 lookup path matched by the current node
			currName = parser.currentName(); // The method getCurrentName() from the type JsonParser is deprecated

			switch (token) {
				case START_OBJECT:
					if (currName == null) { // current token is null, means either the current node is the root, or is one of the array items of type object.
						if (!currentPath.empty()) { // not the root, it is one of the array items of type object
							currentPath.peek().next(); // record the array index of this item
						}
						for (idx = 0; idx < lookupCount; idx ++) {
							switch (Path.match(currentPath, null, lookupPaths.get(idx))) {
								case 1:
									ontrack = true;
									break;
								case 2:
									// do not push to stacks here because after 'readValueAsTree', the corresponding END_OBJECT event is not fired
									matched = true;
									action.exec(idx, seq, token, currName, Path.toArray(currentPath), true, parser.readValueAsTree(), out);
									break;
							}
						}
					} else if (lookupCount > 0) {
						currPath = Path.instance(currName);
						for (idx = 0; idx < lookupCount; idx ++) {
							switch (Path.match(currentPath, currPath, lookupPaths.get(idx))) {
								case 1:
									ontrack = true;
									break;
								case 2: // found!
									// do not push to stacks here because after 'readValueAsTree', the corresponding END_OBJECT event is not fired
									matched = true;
									action.exec(idx, seq, token, currName, Path.toArray(currentPath), true, parser.readValueAsTree(), out);
									break;
							}
						}
						if (matched) {
							break;
						} else {
							if (ontrack || !skip) {
								currentPath.push(currPath);
							} else {
								parser.skipChildren();
							}
						}
					} else {
						currentPath.push(Path.instance(currName));
					}
					action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, null, out);
					break;
				case END_OBJECT:
					if (currName != null) {
						if (!currentPath.empty()) {
							currPath = currentPath.peek();
							if (!currPath.name().equals(currName)) {
								throw new RuntimeException(String.format(ERR_INVALID_PATH, currPath.name(), currName));
							}
							currentPath.pop();
						}
					} else if (found) {
						// since at least 1 lookup has been matched when processing the current nameless object (an array item),
						// and the end of this array item is reached, increment the result sequence num and clear the 'found' flag
						seq ++;
						found = false;
					}
					break;
				case START_ARRAY:
					if (currName == null) {
						// TODO HERE
					} else if (lookupCount > 0) {
						currPath = Path.instance(currName, -1);
						for (idx = 0; idx < lookupCount; idx ++) {
							switch (Path.match(currentPath, currPath, lookupPaths.get(idx))) {
								case 1:
									ontrack = true;
									break;
								case 2: // found!
									matched = true; // do not push to stacks here because after 'readValueAsTree', the corresponding END_ARRAY event is not fired
									action.exec(idx, seq, token, currName, Path.toArray(currentPath), true, parser.readValueAsTree(), out);
									break;
							}
						}
						if (matched) {
							break;
						} else {
							if (ontrack || !skip) {
								currentPath.push(currPath);
							} else {
								parser.skipChildren();
							}
						}
					} else {
						currentPath.push(Path.instance(currName, -1));
					}
					action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, null, out);
					break;
				case END_ARRAY:
					if (currName != null && !currentPath.empty()) {
						currPath = currentPath.peek();
						if (!currPath.name().equals(currName)) {
							throw new RuntimeException(String.format(ERR_INVALID_PATH, currPath.name(), currName));
						}
						currentPath.pop();
					}
					break;
				case VALUE_STRING:
					if (currName == null) {
						// current token is null, means either the current node is the root, or is one of the array items of type object.
						if (!currentPath.empty()) {
							// not the root, it is one of the array items of type object
							currentPath.peek().next();
						}
					}
					for (idx = 0; idx < lookupCount; idx ++) {
						if (Path.match(currentPath, Path.instance(currName), lookupPaths.get(idx)) == 2) {
							matched = true;
							action.exec(idx, seq, token, currName, Path.toArray(currentPath), true, parser.getText(), out);
						}
					}
					if (!matched) action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, parser.getText(), out);
					break;
				case VALUE_TRUE:
				case VALUE_FALSE:
					if (currName == null) {
						// current token is null, means either the current node is the root, or is one of the array items of type object.
						if (!currentPath.empty()) {
							// not the root, it is one of the array items of type object
							currentPath.peek().next();
						}
					}
					for (idx = 0; idx < lookupCount; idx ++) {
						if (Path.match(currentPath, Path.instance(currName), lookupPaths.get(idx)) == 2) {
							matched = true;
							action.exec(idx, seq, token, currName, Path.toArray(currentPath), true, parser.getText(), out);
						}
					}
					if (!matched) action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, parser.getBooleanValue(), out);
					break;
				case VALUE_NUMBER_INT:
					if (currName == null) {
						// current token is null, means either the current node is the root, or is one of the array items of type object.
						if (!currentPath.empty()) {
							// not the root, it is one of the array items of type object
							currentPath.peek().next();
						}
					}
					for (idx = 0; idx < lookupCount; idx ++) {
						if (Path.match(currentPath, Path.instance(currName), lookupPaths.get(idx)) == 2) {
							matched = true;
							action.exec(idx, seq, token, currName, Path.toArray(currentPath), true, parser.getText(), out);
						}
					}
					if (!matched) action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, parser.getLongValue(), out);
					break;
				case VALUE_NUMBER_FLOAT:
					if (currName == null) {
						// current token is null, means either the current node is the root, or is one of the array items of type object.
						if (!currentPath.empty()) {
							// not the root, it is one of the array items of type object
							currentPath.peek().next();
						}
					}
					for (idx = 0; idx < lookupCount; idx ++) {
						if (Path.match(currentPath, Path.instance(currName), lookupPaths.get(idx)) == 2) {
							matched = true;
							action.exec(idx, seq, token, currName, Path.toArray(currentPath), true, parser.getText(), out);
						}
					}
					if (!matched) action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, parser.getDecimalValue(), out);
					break;
				case VALUE_EMBEDDED_OBJECT:
					if (currName == null) {
						// current token is null, means either the current node is the root, or is one of the array items of type object.
						if (!currentPath.empty()) {
							// not the root, it is one of the array items of type object
							currentPath.peek().next();
						}
					}
					for (idx = 0; idx < lookupCount; idx ++) {
						if (Path.match(currentPath, Path.instance(currName), lookupPaths.get(idx)) == 2) {
							matched = true;
							action.exec(idx, seq, token, currName, Path.toArray(currentPath), true, parser.getText(), out);
						}
					}
					if (!matched) action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, parser.getEmbeddedObject(), out);
					break;
				case VALUE_NULL:
					if (currName == null) {
						// current token is null, means either the current node is the root, or is one of the array items of type object.
						if (!currentPath.empty()) {
							// not the root, it is one of the array items of type object
							currentPath.peek().next();
						}
					}
					for (idx = 0; idx < lookupCount; idx ++) {
						if (Path.match(currentPath, Path.instance(currName), lookupPaths.get(idx)) == 2) {
							matched = true;
							action.exec(idx, seq, token, currName, Path.toArray(currentPath), true, parser.getText(), out);
						}
					}
					if (!matched) action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, null, out);
					break;
				// case FIELD_NAME:
				// 	break;
				// case NOT_AVAILABLE:
				// 	break;
				default:
			}
			if (!found && matched) found = true; // remember a lookup has been matched
			token = parser.nextToken();
		}
	}

	/**
	 * Process JSON from the given input file and potentially write to the given output file.
	 * @param input   path of the input file.
	 * @param output  path of the output file.
	 * @param lookups JSON paths of the items to lookup, traverse the entire input file if null.
	 * @param skip    skip processing of subtrees not in the lookup path, no effect if lookup is null.
	 * @param action  action to be taken on JSON elements received during parsing.
	 * @throws JsonParseException
	 * @throws IOException
	 */
	public static final void process(
		String input,
		String output,
		String[][] lookups,
		boolean skip,
		Action action
	) throws JsonParseException, IOException {
		if (input == null) {
			throw new RuntimeException(ERR_INPUT_MISSING);
		}
		JsonFactory factory = new MappingJsonFactory();
		JsonParser parser = factory.createParser(new File(input));

		if (output != null) {
			if (Files.exists(Paths.get(output), LinkOption.NOFOLLOW_LINKS)) {
				throw new RuntimeException(String.format("\"%s\" already exists", output));
			}
			try (PrintStream out = new PrintStream(new FileOutputStream(output))) {
				process(parser, out, lookups, skip, action);
			}
		} else {
			process(parser, System.out, lookups, skip, action);
		}
	}

	/**
	 * Process JSON with inputs from command-line arguments.
	 * @param cfg    parsed command-line arguments.
	 * @param action action to be taken on JSON elements received during parsing.
	 * @throws JsonParseException
	 * @throws IOException
	 */
	public static final void process(
		JsonProcessor.Config cfg,
		Action action
	) throws JsonParseException, IOException {
		if (cfg == null) {
			throw new RuntimeException(ERR_CGF_MISSING);
		}

		process(
			cfg.inputFile(),
			cfg.outputFile(),
			cfg.jsonPaths(),
			cfg.isSkipChild(),
			action
		);
	}
}
