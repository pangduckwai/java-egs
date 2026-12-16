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
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Stack;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.MappingJsonFactory;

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

	private static final String SBT = "[";    // Square Bracket sTart
	private static final String SBE = "]";    // Square Bracket End
	private static final String SBS = "[]";   // Square BracketS
	private static final String SBF = "[%d]"; // Square Bracket Format

	public static class Path {
		private String n;
		/**
		 * name of the path item.
		 */
		public String name() {
			return n;
		}

		private int[] i;
		/**
		 * indices of the path item if it is part of an array.
		 * - <empty> the node is not an element of an array.
		 * - (i[x] == -1) means this path is referring to all elements inside the path item, which is an array.
		 */
		public int[] index() {
			return i;
		}

		/**
		 * Increment the array index of the latest level.
		 */
		public int nextIndex(int lvl) {
			if (i.length <= 0) {
				return -2;
			// } else if (lvl < 0) {
			// 	return -1;
			} else if (lvl < 0 || lvl >= i.length) {
				throw new RuntimeException(String.format(ERR_INVALID_PATH, n, Integer.toString(lvl)));
			}
			i[lvl] ++;
			for (int j = lvl + 1; j < i.length; j ++) {
				i[j] = -1;
			}
			return i[lvl];
		}

		/**
		 * Add a level of the array index.
		 */
		public int nextLevel() {
			int j;
			int[] t = new int[i.length + 1];
			for (j = 0; j < i.length; j ++) {
				t[j] = i[j];
			}
			t[j] = -1;
			i = t;
			return j;
		}

		private Path(String name, int... index) {
			n = name;
			if (index != null && index.length > 0) {
				i = new int[index.length];
				for (int j = 0; j < index.length; j ++)
					i[j] = index[j];
			} else {
				i = new int[0];
			}
		}

		public static final Path instance(String name) {
			return new Path(name);
		}
		public static final Path instance(String name, int... index) {
			return new Path(name, index);
		}

		@Override 
		public final String toString() {
			if (i.length <= 0) {
				return n;
			} else {
				StringBuilder sb = new StringBuilder(n);
				for (int j = 0; j < i.length; j ++) {
					if (i[j] == -1) {
						sb.append(SBS);
					} else {
						sb.append(String.format(SBF, i[j]));
					}
				}
				return sb.toString();
			}
		}

		/**
		 * Returns < 0 if not equal, return 0 if loosely equal, return > 0 if matched exactly.
		 * NOTE for 'loose' mode (return 0): a._equals(b) is not the same as b._equal(a) !!!
		 *  #  [self]   [other]  [result]                              remarks
		 * == ========  =======  ========  ================================================================
		 * 01  x        y           -1     regardless of Path.i dimensions, since Path.n is not the same!!!
		 * 02  x        x[]         -1     non-array never match an array
		 * 03  x[]      x           -1     array never match a non-array
		 * 04  x[]      x[]          1     unspecified index matches unspecified index
		 * 05  x[]      x[1]         0     unspecified index loosely equal to specified index
		 * 06  x[1]     x[]          1     compare to result of case '05'
		 * 07  x[1]     x[1]         1
		 * 08  x[1]     x[2]        -1     specified indices must match
		 * 09  x[]      x[][]        0
		 * 10  x[][]    x[][]        1     dimensions must be the same for full match
		 * 11  x[][]    x[]         -1     compare to result of case '09'
		 * 12  x[1]     x[1][]       0
		 * 13  x[1]     x[1][2]      0
		 * 14  x[1][]   x[1][]       1
		 * 15  x[1][]   x[1][2]      0
		 * 16  x[1][2]  x[1][2]      1
		 * 17  x[1][3]  x[1][2]     -1
		 */
		private final int _equals(Path oth) {
			if (!n.equals(oth.n)) return -1; // rule 01
			if (i.length <= 0) {
				if (oth.i.length > 0)
					return -1; // rule 02
				else
					return 1; // 'oth' is also a non-array
			}
			if (i.length > oth.i.length) return -1; // rule 03, 11

			int c = 0;
			for (int j = 0; j < i.length; j ++) {
				if (i[j] == oth.i[j]) {
					c ++; // rule 04, 07, 10, 14, 16
				} else {
					if (oth.i[j] != -1) { // 'other' has specified index
						if (i[j] != -1) return -1; // rule 08, 17
					} else {
						if (i[j] != -1) c ++; // rule 06
					}
				}
			}
			if (c == oth.i.length) {
				return 1;
			}
			return 0;
		}

		@Override 
		public final boolean equals(Object o) {
			if (!(o instanceof Path)) return false;
			Path oth = (Path) o;
			if (_equals(oth) <= 0) {
				return false;
			}
			return true;
		}

		public static final Path parse(String str) {
			if (str == null) {
				return null;
			}

			int il = 0; // last index
			int is = str.indexOf(SBT);
			int ie = str.indexOf(SBE);
			if (is < 0 && ie < 0) { // no '[' and ']'
				return instance(str); // non-array path
			}

			String key = str.substring(0, is);
			List<Integer> lst = new ArrayList<>();
			boolean okay = false;
			while (is >= 0 && ie >= 0) {
				okay = false;
				if (ie <= is || is < il) {
					// throw new RuntimeException(String.format(ERR_PATH_FORMAT, str));
					throw new RuntimeException(String.format("'%s' error: %d : %d (%d)", str, is, ie, il));
				} else if (is == (ie - 1)) {
					lst.add(-1); // "[]" - all items in the array
					okay = true;
				} else {
					try {
						lst.add(Integer.parseInt(str.substring(is+1, ie)));
						okay = true;
					} catch (NumberFormatException e) {
						throw new RuntimeException(String.format(ERR_INVALID_PATH, str, e));
					}
				}
				il = ie + 1;
				is = str.indexOf(SBT, il);
				ie = str.indexOf(SBE, il);
			}

			if (okay) {
				return instance(key, lst.stream().mapToInt(i -> i).toArray());
			}
			throw new RuntimeException(String.format(ERR_PATH_FORMAT, str));
		}

		public static final String path(Collection<Path> coll, boolean name) {
			if (coll.size() < 1) return JavaEgs.EMPTY;
			Iterator<Path> itr = coll.iterator();
			StringBuilder sb = new StringBuilder(name ? itr.next().name() : itr.next().toString());
			for (; itr.hasNext();) {
				sb.append(JavaEgs.PERIOD).append(name ? itr.next().name() : itr.next().toString());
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
			int r, i, c = 0;
			for (i = 0; i < p; i ++) {
				if (i >= k) break; // path has more items than lookup
				r = path.get(i)._equals(lookup.get(i));
				if (r < 0)
					break; // use "not equal" + break to ensure the mathcing is consecutive
				else if (r == 0)
					c ++;
				else
					c += 2;
			}

			// if the loop break early because of 1) partially matched or non-matching item found half way, or 2) path has more items than lookup,
			// there is no point to process the additional 'last' node
			if (last != null && i == p && i < k) {
				p ++;
				r = last._equals(lookup.get(i));
				if (r == 0)
					c ++;
				else if (r > 0)
					c += 2;
			}

			if (c < (p*2)-1) {
				return -1; // not match
			} else if (c == k*2) {
				if (p > k) {
					return 3; // already matched, but the path is a deeper node
				}
				return 2; // matched
			} else if (c == (k*2)-1) {
				return 1; // match entire array for arrays, ontrack for others
			} else {
				return 0; // ontrack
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
		Map<String, Integer> arrayLevel = new HashMap<>();
		int seq = 0, currArrayIdx; // sequence num of matched results
		boolean found = false; // flag to indicate at least a match has been found in one of the previous JSON node
		String currName, currArrayPath;
		Path currPath;

		while (token != null) {
			boolean ontrack = false; // 'ontrack' means the current node is in one of the search path, but not reached the lookup target yet
			boolean matched = false; // 'matched' means at least 1 lookup path matched by the current node
			currName = parser.currentName(); // The method getCurrentName() from the type JsonParser is deprecated
			currArrayPath = Path.path(currentPath, true);
			currArrayIdx = arrayLevel.get(currArrayPath) == null ? -1 : arrayLevel.get(currArrayPath);

			switch (token) {
				case START_OBJECT:
					if (currName == null) { // current token is null, means either the current node is the root, or is one of the array items of type object.
						if (found) {
							seq ++;
							found = false; // reset any pending founds
						}
						if (!currentPath.empty()) { // not the root, it is one of the array items of type object
							currentPath.peek().nextIndex(currArrayIdx); // record the array index of this item
						}
						for (idx = 0; idx < lookupCount; idx ++) {
							switch (Path.match(currentPath, null, lookupPaths.get(idx))) {
								case 0:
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
								case 0:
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
					action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, null, out); // TODO TEMP - to be removed
					break;
				case START_ARRAY:
					if (currName == null) {  // current token is null, means either the current node is the root, or is one of the array items of type array.
						if (!currentPath.empty()) {
							if (currentPath.peek().index().length - 1 <= currArrayIdx) { // not the root, it is one of the array items of type array
								currentPath.peek().nextLevel();
							}
							arrayLevel.merge(currArrayPath, 0, (a, b) -> a + 1);
							currentPath.peek().nextIndex(currArrayIdx);
						}
						for (idx = 0; idx < lookupCount; idx ++) {
							switch (Path.match(currentPath, null, lookupPaths.get(idx))) {
								case 0:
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
							currArrayPath = Path.path(currentPath, true);
							if (arrayLevel.containsKey(currArrayPath)) {
								arrayLevel.merge(currArrayPath, 0, (a, b) -> a - 1);
							}
							break;
						}
					} else if (lookupCount > 0) {
						currPath = Path.instance(currName, -1);
						for (idx = 0; idx < lookupCount; idx ++) {
							switch (Path.match(currentPath, currPath, lookupPaths.get(idx))) {
								case 0:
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
								arrayLevel.put(Path.path(currentPath, true), 0);
							} else {
								parser.skipChildren();
							}
						}
					} else {
						currentPath.push(Path.instance(currName, -1));
					}
					action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, null, out);
					//action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, String.format("a '%s' - LEVEL: %d; LENGTH: %d", Path.path(currentPath, true), arrayLevel.get(Path.path(currentPath, true)), currentPath.peek().index().length), out); // TODO - to be removed
					break;
				case END_ARRAY:
					if (currName != null) {
						if (!currentPath.empty()) {
							currPath = currentPath.peek();
							if (!currPath.name().equals(currName)) {
								throw new RuntimeException(String.format(ERR_INVALID_PATH, currPath.name(), currName));
							}
							currentPath.pop();
						}
					} else {
						currArrayPath = Path.path(currentPath, true);
						if (arrayLevel.containsKey(currArrayPath)) {
							arrayLevel.merge(currArrayPath, 0, (a, b) -> a - 1);
						}
					}
					action.exec(-1, -1, token, currName, Path.toArray(currentPath), false, null, out); // TODO TEMP - to be removed
					break;
				case VALUE_STRING:
					if (currName == null) {
						// current token is null, means either the current node is the root, or is one of the array items of type object.
						if (!currentPath.empty()) {
							// not the root, it is one of the array items of type object
							currentPath.peek().nextIndex(currArrayIdx);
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
							currentPath.peek().nextIndex(currArrayIdx);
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
							currentPath.peek().nextIndex(currArrayIdx);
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
							currentPath.peek().nextIndex(currArrayIdx);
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
							currentPath.peek().nextIndex(currArrayIdx);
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
							currentPath.peek().nextIndex(currArrayIdx);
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
