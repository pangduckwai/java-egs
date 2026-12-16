package org.sea9.java.jegs;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Stack;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.MappingJsonFactory;

@SpringBootTest
class JavaEgsTests {
	@Test
	void contextLoads() {
	}

	@Test
	public void nullTest() throws Exception {
		String s1 = "Hello";
		String s2 = null;
		String s3 = "Hello";
		String s4 = "There";
		String s5 = null;

		assertFalse(s1.equals(s2));
		assertTrue(s1.equals(s3));
		assertFalse(s1.equals(s4));
		assertThrows(NullPointerException.class, () -> s1.startsWith(s5));
	}

	@Test
	public void splitTest() throws Exception {
		String[] xpt = {"hello", "there", "how", "are", "you", "doing?"};
		String str = "hello, there ,how, are , you, doing?";
		String[] lst = str.split("[\\s]*,[\\s]*");
		assertArrayEquals(xpt, lst);
	}

	private static final int _iftest(boolean a, boolean b) {
		int rst = 0;
		if (a) {
			rst = 1;
		} else if (b) {
			rst = 2;
		} else {
			rst = 3;
		}
		return rst;
	}

	@Test 
	public void ifTest() throws Exception {
		boolean[][] tt = {
			{true, true},
			{true, false},
			{false, true},
			{false, false}
		};
		int idx = 0;
		for (boolean[] f : tt) {
			System.out.printf("%d: %5b %5b -> %d\n", idx, f[0], f[1], _iftest(f[0], f[1]));
			idx ++;
		}
	}

	@Test 
	public void loopTest() throws Exception {
		int i, j, k, cnt = 0;

		for (i = 0; i < 10; i ++);

		for (j = 0; j < 10; j ++) {
			if (cnt >= 4) break;
			cnt ++;
		}

		for (k = 0; k < 10; k ++) {
			if (k >= 4) break;
		}

		System.out.printf("I: %d; J: %d; K: %d\n", i, j, k);
	}

	public void stackTest() throws Exception {
		Stack<JsonProcessor.Path> stack = new Stack<>();
		stack.push(JsonProcessor.Path.parse("this"));
		stack.push(JsonProcessor.Path.parse("is"));
		stack.push(JsonProcessor.Path.parse("a"));
		stack.push(JsonProcessor.Path.parse("test"));
		stack.push(JsonProcessor.Path.parse("only"));

		JsonProcessor.Path pop;
		String pth;
		int cnt = 0;
		while (!stack.isEmpty()) {
			pop = stack.pop();
			pth = JsonProcessor.Path.path(stack, false);
			switch (cnt) {
				case 0:
					assertEquals("only", pop.name());
					assertEquals("this.is.a.test", pth);
					break;
				case 1:
					assertEquals("test", pop.name());
					assertEquals("this.is.a", pth);
					break;
				case 2:
					assertEquals("a", pop.name());
					assertEquals("this.is", pth);
					break;
				case 3:
					assertEquals("is", pop.name());
					assertEquals("this", pth);
					break;
				case 4:
					assertEquals("this", pop.name());
					assertEquals("", pth);
					break;
			}
			cnt ++;
		}
	}

	@Test
	public void mapTest() throws Exception {
		String[] keys = {"hello", "there", "!", "how", "are", "you"};
		Map<String, Integer> map = new HashMap<>();
		map.put("how", 2);
		map.put("hello", 0);
		map.put("are", 3);
		map.put("there", 1);
		map.put("you", 4);
		for (String key : keys) {
			map.merge(key, 0, (a, b) -> a + 1);
		}
		for (String key : keys) {
			System.out.printf("%5s = %d\n", key, map.get(key));
		}
	}
	
	@Test 
	public void buildPathTest() throws Exception {
		Stack<JsonProcessor.Path> stack = new Stack<>();
		stack.push(JsonProcessor.Path.instance("you"));
		stack.push(JsonProcessor.Path.instance("are"));
		stack.push(JsonProcessor.Path.instance("how", 2));
		stack.push(JsonProcessor.Path.instance("there", 3, 5));
		stack.push(JsonProcessor.Path.instance("hello"));
		System.out.println(JsonProcessor.Path.path(stack, false));
	}

	@Test 
	public void toArrayTest() throws Exception {
		Stack<JsonProcessor.Path> stack = new Stack<>();
		stack.push(JsonProcessor.Path.instance("you"));
		stack.push(JsonProcessor.Path.instance("are"));
		stack.push(JsonProcessor.Path.instance("how", 2));
		stack.push(JsonProcessor.Path.instance("there", 3, 5));
		stack.push(JsonProcessor.Path.instance("hello"));
		String[] buff = JsonProcessor.Path.toArray(stack);
		List<String> list = new ArrayList<>();
		for (String buf : buff) {
			list.add(buf);
		}
		System.out.println(list);
	}

	@Test
	public void parsePathTest() throws Exception {
		String[] paths = {"hello", "hello[", "hell[]", "hello[]", "helloo[]", "hello]", "hello[49]", "hello[X]", null, "hello[4][9]"};
		int cnt = 0;
		JsonProcessor.Path p;
		for (String path : paths) {
			switch (cnt) {
				case 1:
				case 5:
				case 7:
					assertThrows(RuntimeException.class, () -> JsonProcessor.Path.parse(path));
					break;
				default:
					p = JsonProcessor.Path.parse(path);
					switch (cnt) {
						case 0:
							assertEquals("hello", p.name());
							assertEquals(0, p.index().length);
							break;
						case 2:
							assertEquals("hell", p.name());
							assertEquals(-1, p.index()[0]);
							break;
						case 3:
							assertEquals("hello", p.name());
							assertEquals(-1, p.index()[0]);
							break;
						case 4:
							assertEquals("helloo", p.name());
							assertEquals(-1, p.index()[0]);
							break;
						case 6:
							assertEquals("hello", p.name());
							assertEquals(49, p.index()[0]);
							break;
						case 8:
							assertNull(p);
							break;
						case 9:
							assertEquals("hello", p.name());
							assertEquals(4, p.index()[0]);
							assertEquals(9, p.index()[1]);
							break;
					}
			}
			cnt ++;
		}
	}


	@Test
	public void equalPathTest() throws Exception {
		String[] pstrs = {
			"x", "x", "x[]", "x[]", "x[]", "x[1]", "x[1]", "x[1]", "x[]", "x[][]", "x[][]",
			"x[1]", "x[1]", "x[1][]", "x[1][]", "x[1][2]", "x[1][3]"
		};
		String[] qstrs = {
			"y", "x[]", "x", "x[]", "x[1]", "x[]", "x[1]", "x[2]", "x[][]", "x[][]", "x[]",
			"x[1][]", "x[1][2]", "x[1][]", "x[1][2]", "x[1][2]", "x[1][2]"
		};

		for (int i = 0; i < pstrs.length; i ++) {
			JsonProcessor.Path p = JsonProcessor.Path.parse(pstrs[i]);
			JsonProcessor.Path q = JsonProcessor.Path.parse(qstrs[i]);

			Class<?>[] parameterType = {JsonProcessor.Path.class};
			Method _equalMethod = p.getClass().getDeclaredMethod("_equals", parameterType);
			_equalMethod.setAccessible(true);

			Number rst = (Number) _equalMethod.invoke(p, q);
			// System.out.printf("%-8s %-8s => %2d\n", p, q, rst);
			switch (i) {
				case 0:
				case 1:
				case 2:
				case 7:
				case 10:
				case 16:
					assertEquals(-1, rst);
					break;
				case 3:
				case 5:
				case 6:
				case 9:
				case 13:
				case 15:
					assertEquals(1, rst);
					break;
				default:
					assertEquals(0, rst);
			}
		}
	}

	@Test
	public void matchPathTest() throws Exception {
		String[][] lookups = {
			{"tree", "branch2", "leaf21"},
			{"tree", "branch3", "leaf30[]"},
			{"tree", "branch4", "leaf40[1][]"},
			{"tree", "branch5", "leaf50[1][1]"},
			{"keys[]"}
		};
		List<List<JsonProcessor.Path>> lookupPaths = new ArrayList<>();
		for (int i = 0; i < lookups.length; i ++) {
			List<JsonProcessor.Path> row = new ArrayList<>();
			for (String lk : lookups[i]) {
				row.add(JsonProcessor.Path.parse(lk));
			}
			lookupPaths.add(row);
		}
		String[][] paths = {
			{"tree", "branch0", "branch01"},
			{"tree", "branch3"},
			{"tree", "branch3"},
			{"tree", "branch3", "leaf30"},
			{"tree", "branch4", "leaf40[1][]"},
			{"tree", "branch5", "leaf50[1][1]"},
			{"keys[]"}
		};
		List<Stack<JsonProcessor.Path>> pathStacks = new ArrayList<>();
		for (int i = 0; i < paths.length; i ++) {
			Stack<JsonProcessor.Path> stack = new Stack<>();
			for (String pt : paths[i]) {
				stack.push(JsonProcessor.Path.parse(pt));
			}
			pathStacks.add(stack);
		}
		JsonProcessor.Path[] lasts = {
			null, null,
			JsonProcessor.Path.parse("leaf30[]"),
			null, null, null, null
		};

		int rst;
		for (int i = 0; i < lookups.length; i ++) {
			for (int j = 0; j < paths.length; j ++) {
				rst = JsonProcessor.Path.match(pathStacks.get(j), lasts[j], lookupPaths.get(i));
				if (rst >= 0) {
					System.out.printf(
						" %-26s (%d) %-26s : %-13s => %2d\n",
						JsonProcessor.Path.path(lookupPaths.get(i), false), j,
						JsonProcessor.Path.path(pathStacks.get(j), false),
						lasts[j], rst
					);
				}

				switch (i) {
					case 0:
						assertEquals(-1, rst);
						break;
					case 1:
						switch (j) {
							case 1:
								assertEquals(0, rst);
								break;
							case 2:
								assertEquals(2, rst);
								break;
							default:
								assertEquals(-1, rst);
						}
						break;
					case 2:
						if (j == 4)
							assertEquals(2, rst);
						else
							assertEquals(-1, rst);
						break;
					case 3:
						if (j == 5)
							assertEquals(2, rst);
						else
							assertEquals(-1, rst);
						break;
					case 4:
						if (j == 6)
							assertEquals(2, rst);
						else
							assertEquals(-1, rst);
						break;
				}
			}
		}
	}

	private static final String JSON =
		"{\r\n" + //
		"  \"id\": \"8cdb6b7b-fb76-42de-881f-abc44022c5d8\",\r\n" + //
		"  \"name\": \"Test\",\r\n" + //
		"  \"tree\": {\r\n" + //
		"    \"branch0\": {\r\n" + //
		"      \"branch00\": {\r\n" + //
		"        \"leaf000\": \"Hello\",\r\n" + //
		"        \"leaf001\": \"there\",\r\n" + //
		"        \"leaf002\": \"how\"\r\n" + //
		"      },\r\n" + //
		"      \"branch01\": {\r\n" + //
		"        \"leaf010\": \"are\",\r\n" + //
		"        \"leaf011\": \"you\",\r\n" + //
		"        \"leaf012\": \"doing\",\r\n" + //
		"        \"leaf013\": \"?\"\r\n" + //
		"      }\r\n" + //
		"    },\r\n" + //
		"    \"branch1\": {\r\n" + //
		"      \"branch10\": {\r\n" + //
		"        \"branch100\": {\r\n" + //
		"          \"leaf1000\": \"I'm\",\r\n" + //
		"          \"leaf1001\": \"fine\",\r\n" + //
		"          \"leaf1002\": \"thanks\"\r\n" + //
		"        },\r\n" + //
		"        \"branch101\": {\r\n" + //
		"          \"leaf1010\": \"what\",\r\n" + //
		"          \"leaf1011\": \"about\",\r\n" + //
		"          \"leaf1012\": \"you\",\r\n" + //
		"          \"leaf1013\": \"?\"\r\n" + //
		"        }\r\n" + //
		"      },\r\n" + //
		"      \"branch11\": {\r\n" + //
		"        \"leaf110\": \"Nice\",\r\n" + //
		"        \"leaf111\": \",\",\r\n" + //
		"        \"leaf112\": \"good\"\r\n" + //
		"      },\r\n" + //
		"      \"branch12\": {\r\n" + //
		"        \"leaf120\": \"to\",\r\n" + //
		"        \"leaf121\": \"know\"\r\n" + //
		"      }\r\n" + //
		"    },\r\n" + //
		"    \"branch2\": {\r\n" + //
		"      \"leaf20\": \"I'm\",\r\n" + //
		"      \"leaf21\": \"fine\",\r\n" + //
		"      \"leaf22\": \"too\",\r\n" + //
		"      \"leaf23\": \"thanks\"\r\n" + //
		"    },\r\n" + //
		"    \"branch3\": {\r\n" + //
		"      \"leaf30\": [{\r\n" + //
		"        \"id\": 301,\r\n" + //
		"        \"msg\": \"Let's\"\r\n" + //
		"      }, {\r\n" + //
		"        \"id\": 302,\r\n" + //
		"        \"msg\": \"drink\"\r\n" + //
		"      }, {\r\n" + //
		"        \"id\": 303,\r\n" + //
		"        \"msg\": \"tea\"\r\n" + //
		"      }],\r\n" + //
		"      \"leaf31\": [\r\n" + //
		"        \"when\", \"free\"\r\n" + //
		"      ]\r\n" + //
		"    },\r\n" + //
		"    \"branch4\": {\r\n" + //
		"      \"leaf40\": [\r\n" + //
		"        [\"0|0\", \"0|1\", \"0|2\"],\r\n" + //
		"        [\"1|0\", \"1|1\", \"1|2\"],\r\n" + //
		"        [\"2|0\", \"2|1\", \"2|2\"]\r\n" + //
		"      ]\r\n" + //
		"    },\r\n" + //
		"    \"branch5\": {\r\n" + //
		"      \"leaf50\": [\r\n" + //
		"        [\r\n" + //
		"          {\"r\": 0, \"c\": 0, \"p\": \"duck\"},\r\n" + //
		"          {\"r\": 0, \"c\": 1, \"p\": \"haan\"},\r\n" + //
		"          {\"r\": 0, \"c\": 2, \"p\": \"yum\"}\r\n" + //
		"        ],\r\n" + //
		"        [\r\n" + //
		"          {\"r\": 1, \"c\": 0, \"p\": \"cha\"},\r\n" + //
		"          {\"r\": 1, \"c\": 1, \"p\": \"?\"},\r\n" + //
		"          {\"r\": 1, \"c\": 2, \"p\": \"yat\"}\r\n" + //
		"        ],\r\n" + //
		"        [\r\n" + //
		"          {\"r\": 2, \"c\": 0, \"p\": \"ding\"},\r\n" + //
		"          {\"r\": 2, \"c\": 1, \"p\": \"yat\"},\r\n" + //
		"          {\"r\": 2, \"c\": 2, \"p\": \"ding\"}\r\n" + //
		"        ]\r\n" + //
		"      ]\r\n" + //
		"    }\r\n" + //
		"  },\r\n" + //
		"  \"keys\": [\r\n" + //
		"    \"id\", \"name\", \"scope\"\r\n" + //
		"  ],\r\n" + //
		"  \"values\": [\r\n" + //
		"    {\r\n" + //
		"      \"key\": \"MEMBER_CODE\",\r\n" + //
		"      \"value\": \"LCHB\",\r\n" + //
		"      \"enabled\": false,\r\n" + //
		"      \"config\": {\r\n" + //
		"        \"env\": \"test\",\r\n" + //
		"        \"hosts\": [\r\n" + //
		"          {\r\n" + //
		"            \"id\": \"001\",\r\n" + //
		"            \"struc\": {\r\n" + //
		"              \"value0\": \"001\",\r\n" + //
		"              \"value1\": {\r\n" + //
		"                \"msg\": \"msg1\"\r\n" + //
		"              },\r\n" + //
		"              \"value2\": {\r\n" + //
		"                \"msg\": \"hello/how/are/you\"\r\n" + //
		"              },\r\n" + //
		"              \"value3\": \"warning 0\"\r\n" + //
		"            }\r\n" + //
		"          }, {\r\n" + //
		"            \"id\": \"002\",\r\n" + //
		"            \"struc\": {\r\n" + //
		"              \"value1\": \"msg2\",\r\n" + //
		"              \"value2\": {\r\n" + //
		"                \"msg\": \"i'm/fine/thanks\"\r\n" + //
		"              },\r\n" + //
		"              \"value3\": \"testing one two three\",\r\n" + //
		"              \"value4\": \"testing four five six\"\r\n" + //
		"            }\r\n" + //
		"          }\r\n" + //
		"        ]\r\n" + //
		"      }\r\n" + //
		"    }, {\r\n" + //
		"      \"key\": \"HOST\",\r\n" + //
		"      \"value\": \"api-uat-p1.cmu.org.hk/u7\",\r\n" + //
		"      \"enabled\": true\r\n" + //
		"    }, {\r\n" + //
		"      \"key\": \"CLIENT_ID\",\r\n" + //
		"      \"value\": \"7HG2ABIKSSNT8LGHI7OBLAFYNZ1DZWUZ\",\r\n" + //
		"      \"enabled\": false,\r\n" + //
		"      \"config\": {\r\n" + //
		"        \"env\": \"prod\",\r\n" + //
		"        \"hosts\": [\r\n" + //
		"          {\r\n" + //
		"            \"id\": \"003\",\r\n" + //
		"            \"struc\": {\r\n" + //
		"              \"value0\": \"003\",\r\n" + //
		"              \"value1\": \"msg3\",\r\n" + //
		"              \"value2\": {\r\n" + //
		"                \"msg\": \"what/about/you\"\r\n" + //
		"              },\r\n" + //
		"              \"value4\": \"huh?\"\r\n" + //
		"            }\r\n" + //
		"          }, {\r\n" + //
		"            \"id\": \"004\",\r\n" + //
		"            \"struc\": {\r\n" + //
		"              \"value0\": \"004\",\r\n" + //
		"              \"value1\": \"msg4\",\r\n" + //
		"              \"value2\": {\r\n" + //
		"                \"msg\": \"i'm/fine/too\"\r\n" + //
		"              },\r\n" + //
		"              \"value3\": \"this is a test\",\r\n" + //
		"              \"value4\": \"this is also a test\"\r\n" + //
		"            }\r\n" + //
		"          }, {\r\n" + //
		"            \"id\": \"005\",\r\n" + //
		"            \"struc\": {\r\n" + //
		"              \"value0\": \"005\",\r\n" + //
		"              \"value1\": \"msg5\",\r\n" + //
		"              \"value3\": \"may day\",\r\n" + //
		"              \"value4\": \"may day may day\"\r\n" + //
		"            }\r\n" + //
		"          }\r\n" + //
		"        ]\r\n" + //
		"      }\r\n" + //
		"    }, {\r\n" + //
		"      \"key\": \"TESTER\",\r\n" + //
		"      \"value\": \"XXXXXX\",\r\n" + //
		"      \"enabled\": true,\r\n" + //
		"      \"note\": \"here!!!\",\r\n" + //
		"      \"config\": {\r\n" + //
		"        \"env\": \"uat\",\r\n" + //
		"        \"hosts\": [\r\n" + //
		"          {\r\n" + //
		"            \"id\": \"006\",\r\n" + //
		"            \"struc\": {\r\n" + //
		"              \"value0\": \"006\",\r\n" + //
		"              \"value2\": {\r\n" + //
		"                \"msg\": \"good/to/know!\"\r\n" + //
		"              },\r\n" + //
		"              \"value3\": \"this is a drill\",\r\n" + //
		"              \"value4\": \"this is not a drill\"\r\n" + //
		"            }\r\n" + //
		"          }\r\n" + //
		"        ]\r\n" + //
		"      }\r\n" + //
		"    }\r\n" + //
		"  ],\r\n" + //
		"  \"mixed\": {\r\n" + //
		"    \"first\": [\r\n" + //
		"      [\r\n" + //
		"        [\r\n" + //
		"          {\"x\": 0, \"y\": 0, \"z\": 0, \"val\": \"this\"},\r\n" + //
		"          {\"x\": 0, \"y\": 0, \"z\": 1, \"val\": \"is\"}\r\n" + //
		"        ],\r\n" + //
		"        [\r\n" + //
		"          {\"x\": 0, \"y\": 1, \"z\": 0, \"val\": \"a\"},\r\n" + //
		"          {\"x\": 0, \"y\": 1, \"z\": 1, \"val\": \"top\"}\r\n" + //
		"        ]\r\n" + //
		"      ],\r\n" + //
		"      [\r\n" + //
		"        [\r\n" + //
		"          {\"x\": 1, \"y\": 0, \"z\": 0, \"val\": \"secret\"},\r\n" + //
		"          {\"x\": 1, \"y\": 0, \"z\": 1, \"val\": \"message\"},\r\n" + //
		"          {\"x\": 1, \"y\": 0, \"z\": 2, \"val\": \",\"}\r\n" + //
		"        ],\r\n" + //
		"        [\r\n" + //
		"          {\"x\": 1, \"y\": 1, \"z\": 0, \"val\": \"stop\"},\r\n" + //
		"          {\"x\": 1, \"y\": 1, \"z\": 1, \"val\": \"reading\"},\r\n" + //
		"          {\"x\": 1, \"y\": 1, \"z\": 2, \"val\": \"immediately\"},\r\n" + //
		"          {\"x\": 1, \"y\": 1, \"z\": 3, \"val\": \"!\"}\r\n" + //
		"        ]\r\n" + //
		"      ],\r\n" + //
		"      [\r\n" + //
		"        [\r\n" + //
		"          {\"x\": 2, \"y\": 0, \"z\": 0, \"val\": \"why\"},\r\n" + //
		"          {\"x\": 2, \"y\": 0, \"z\": 1, \"val\": \"are\"},\r\n" + //
		"          {\"x\": 2, \"y\": 0, \"z\": 2, \"val\": \"you\"},\r\n" + //
		"          {\"x\": 2, \"y\": 0, \"z\": 3, \"val\": \"still\"},\r\n" + //
		"          {\"x\": 2, \"y\": 0, \"z\": 4, \"val\": \"here?\"}\r\n" + //
		"        ],\r\n" + //
		"        [\r\n" + //
		"          {\"x\": 2, \"y\": 1, \"z\": 0, \"val\": \"STOP\"},\r\n" + //
		"          {\"x\": 2, \"y\": 1, \"z\": 1, \"val\": \"READING\"},\r\n" + //
		"          {\"x\": 2, \"y\": 1, \"z\": 2, \"val\": \"already!\"}\r\n" + //
		"        ]\r\n" + //
		"      ]\r\n" + //
		"    ],\r\n" + //
		"    \"bridge\": {\r\n" + //
		"      \"msg\": {\r\n" + //
		"        \"type\": \"obj\",\r\n" + //
		"        \"val\": \"i\"\r\n" + //
		"      }\r\n" + //
		"    },\r\n" + //
		"    \"second\": [\r\n" + //
		"      [\r\n" + //
		"        {\"x\": 0, \"y\": 0, \"val\": \"said\"},\r\n" + //
		"        {\"x\": 0, \"y\": 1, \"val\": \"get\"}\r\n" + //
		"      ],\r\n" + //
		"      [\r\n" + //
		"        {\"x\": 1, \"y\": 0, \"val\": \"lost\"},\r\n" + //
		"        {\"x\": 1, \"y\": 1, \"val\": \"now\"},\r\n" + //
		"        {\"x\": 1, \"y\": 2, \"val\": \"!!!\"}\r\n" + //
		"      ]\r\n" + //
		"    ]\r\n" + //
		"  },\r\n" + //
		"  \"not\": {\r\n" + //
		"    \"shown\": {\r\n" + //
		"      \"if\": {\r\n" + //
		"        \"__skipped\": \"not shown if skipped\"\r\n" + //
		"      }\r\n" + //
		"    }\r\n" + //
		"  },\r\n" + //
		"  \"_scope\": \"environment\",\r\n" + //
		"  \"_at\": \"2025-09-17T03:49:12.773Z\",\r\n" + //
		"  \"_using\": \"Postman/9.8.7\"\r\n" + //
		"}";

	public interface Assert {
		public void exec(
			int lookupIndex,
			int lookupSequence,
			JsonToken tokenType,
			String tokenName,
			String[] tokenPath,
			Object value,
			JsonNode node
		);
	}

	private void _parseTest(
		boolean skip,
		boolean display,
		String[][] lookups,
		int expectedFinds,
		Assert validate
	) throws Exception {
		JsonFactory factory = new MappingJsonFactory();
		JsonParser parser = factory.createParser(JSON);
		ArrayList<Object> count = new ArrayList<>();
		ArrayList<Object> skipped = new ArrayList<>();
		if (display) System.out.println(">>> PARSE TEST Starting <<<");
		JsonProcessor.process(
			parser, System.out, lookups, skip,
			(idx, seq, token, key, curr, found, val, out) -> {
				StringBuilder path = new StringBuilder(JavaEgs.ROOT);
				if (curr.length > 0)
					path.append(JavaEgs.COLON).append(curr[0]);
				for (int i = 1; i < curr.length; i ++)
					path.append(JavaEgs.PERIOD).append(curr[i]);

				String find = JavaEgs.EMPTY;
				if (found) {
					assertNotEquals(-1, idx);
					assertNotEquals(-1, seq);
					count.add(val);
					find = String.format(JavaEgs.FOUND, seq, idx);
					path.append(JavaEgs.COLON).append(key == null ? "<null>" : key);

					JsonNode node = null;
					try {
						node = (JsonNode) val;
					} catch (ClassCastException e) {}

					if (validate != null) {
						validate.exec(idx, seq, token, key, curr, val, node);
					}
				} else if (key != null && token != JsonToken.START_OBJECT && token != JsonToken.START_ARRAY) {
					path.append(JavaEgs.COLON).append(key == null ? "<null>" : key);
				}
				if (key != null && key.equals("__skipped")) skipped.add(val);

				if (display) {
					if (val != null) {
						out.printf("%-9s %-21s %-49s (\"%s\")%s%n", key == null ? "<null>" : key, token, path, val, find);
					} else {
						out.printf("%-9s %-21s %-49s%s%n", key == null ? "<null>" : key, token, path, find);
					}
				}
			}
		);
		assertTrue(skip ? skipped.size() <= 0 : skipped.size() > 0);
		if (expectedFinds >= 0) assertEquals(expectedFinds, count.size());
		if (display) System.out.println(">>> PARSE TEST Ended <<<");
	}

	@Test
	public void parseTest01() throws Exception {
		String[][] lookups = {{"tree", "branch1", "branch11", "leaf110"}};
		Assert validate = (idx, seq, token, key, curr, val, node) -> assertEquals("Nice", val);
		_parseTest(true, false, lookups, 1, validate);
		_parseTest(false, false, lookups, 1, validate);
	}

	@Test
	public void parseTest02() throws Exception {
		String[][] lookups = {{"keys[]"}};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			assertTrue(node.isArray());
			assertEquals("[\"id\",\"name\",\"scope\"]", node.toString());
		};
		_parseTest(true, false, lookups, 1, validate);
		_parseTest(false, false, lookups, 1, validate);
	}

	@Test
	public void parseTest03() throws Exception {
		String[][] lookups = {
			{"tree", "branch1", "branch10"},
			{"tree", "branch3", "leaf30[]", "msg"}
		};
		ArrayList<String> count = new ArrayList<>();
		String[] expects = {"Let's", "drink", "tea"}, conv = {};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			switch (idx) {
				case 0:
					assertTrue(node.isObject());
					assertEquals(
						"{\"branch100\":{\"leaf1000\":\"I'm\",\"leaf1001\":\"fine\",\"leaf1002\":\"thanks\"},\"branch101\":{\"leaf1010\":\"what\",\"leaf1011\":\"about\",\"leaf1012\":\"you\",\"leaf1013\":\"?\"}}",
						node.toString()
					);
					break;
				case 1:
					count.add((String) val);
					break;
				default:
					assertTrue(false);
			}
		};
		_parseTest(true, false, lookups, 4, validate);
		assertArrayEquals(expects, count.toArray(conv));

		count.clear();
		_parseTest(false, false, lookups, 4, validate);
		assertArrayEquals(expects, count.toArray(conv));
	}

	@Test
	public void parseTest04() throws Exception {
		String[][] lookups = {
			{"tree", "branch3", "leaf30[]"},
			{"tree", "branch3", "leaf31[]"},
			{"values[]", "config", "hosts[]", "struc", "value2"},
			{"values[]", "note"}
		};
		ArrayList<String> count = new ArrayList<>();
		String[] expects = {
			"{\"msg\":\"hello/how/are/you\"}",
			"{\"msg\":\"i'm/fine/thanks\"}",
			"{\"msg\":\"what/about/you\"}",
			"{\"msg\":\"i'm/fine/too\"}",
			"{\"msg\":\"good/to/know!\"}"
		}, conv = {};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			switch (idx) {
				case 0:
					assertTrue(node.isArray());
					assertEquals("[{\"id\":301,\"msg\":\"Let's\"},{\"id\":302,\"msg\":\"drink\"},{\"id\":303,\"msg\":\"tea\"}]", node.toString());
					break;
				case 1:
					assertTrue(node.isArray());
					assertEquals("[\"when\",\"free\"]", node.toString());
					break;
				case 2:
					assertTrue(node.isObject());
					count.add(node.toString());
					break;
				case 3:
					assertEquals("here!!!", val);
					break;
				default:
					assertTrue(false);
			}
		};
		_parseTest(true, false, lookups, 8, validate);
		assertArrayEquals(expects, count.toArray(conv));

		count.clear();
		_parseTest(false, false, lookups, 8, validate);
		assertArrayEquals(expects, count.toArray(conv));
	}

	@Test
	public void parseTest05() throws Exception {
		String[][] lookups = {
			{"values[]", "config", "hosts[]", "struc", "value1"},
			{"values[]", "config", "hosts[]", "struc", "value2", "msg"}
		};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			switch (seq) {
				case 0:
					switch (idx) {
						case 0:
							assertEquals("{\"msg\":\"msg1\"}", node.toString());
							break;
						case 1:
							assertEquals("hello/how/are/you", val);
							break;
					}
					break;
				case 1:
					assertEquals(idx == 0 ? "msg2" : "i'm/fine/thanks", val);
					break;
				case 2:
					assertEquals(idx == 0 ? "msg3" : "what/about/you", val);
					break;
				case 3:
					assertEquals(idx == 0 ? "msg4" : "i'm/fine/too", val);
					break;
				case 4:
					assertEquals(0, idx);
					assertEquals("msg5", val);
					break;
				case 5:
					assertEquals(1, idx);
					assertEquals("good/to/know!", val);
					break;
				default:
					assertTrue(false);
			}
		};
		_parseTest(true, false, lookups, 10, validate);
		_parseTest(false, false, lookups, 10, validate);
	}

	@Test
	public void parseTest06() throws Exception {
		String[][] lookups = {
			{"values[]", "config", "hosts[]", "struc", "value2", "msg"},
			{"values[]", "config", "hosts[]", "struc", "value1"},
			{"values[]", "config", "hosts[]", "struc", "value3"},
			{"values[]", "config", "hosts[]", "struc", "value4"}
		};
		String[][] expects = {
			{"hello/how/are/you", "{\"msg\":\"msg1\"}", "warning 0", null},
			{"i'm/fine/thanks", "msg2", "testing one two three", "testing four five six"},
			{"what/about/you", "msg3", null, "huh?"},
			{"i'm/fine/too", "msg4", "this is a test", "this is also a test"},
			{null, "msg5", "may day", "may day may day"},
			{"good/to/know!", null, "this is a drill", "this is not a drill"},
		};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			if (seq == 0 && idx == 1) {
				assertEquals(expects[seq][idx], node.toString());
			} else {
				assertEquals(expects[seq][idx], val);
			}
		};
		_parseTest(true, false, lookups, 20, validate);
		_parseTest(false, false, lookups, 20, validate);
	}

	@Test
	public void parseTest07() throws Exception {
		String[][] lookups = {
			{"values[]", "config", "hosts[]", "struc", "value2", "msg"},
			{"values[]", "config", "hosts[]", "struc", "value1"},
			{"tree", "branch1", "branch10", "branch101", "leaf1013"},
			{"values[]", "config", "hosts[]", "struc", "value0"}
		};
		String[][] expects = {
			{null, null, "?", null},
			{"hello/how/are/you", "{\"msg\":\"msg1\"}", "?", "001"},
			{"i'm/fine/thanks", "msg2", null, null},
			{"what/about/you", "msg3", null, "003"},
			{"i'm/fine/too", "msg4", null, "004"},
			{null, "msg5", null, "005"},
			{"good/to/know!", null, null, "006"},
		};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			if (seq == 1 && idx == 1) {
				assertEquals(expects[seq][idx], node.toString());
			} else {
				assertEquals(expects[seq][idx], val);
			}
		};
		_parseTest(true, false, lookups, 16, validate);
		_parseTest(false, false, lookups, 16, validate);
	}

	@Test
	public void parseTest08() throws Exception {
		String[][] lookups = {
			{"tree", "branch0", "branch01", "leaf013"},
			{"tree", "branch1", "branch10", "branch101", "leaf1013"},
			{"tree", "branch2"}
		};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			switch (idx) {
				case 0:
					assertEquals("?", val);
					break;
				case 1:
					assertEquals("?", val);
					break;
				case 2:
					assertEquals("{\"leaf20\":\"I'm\",\"leaf21\":\"fine\",\"leaf22\":\"too\",\"leaf23\":\"thanks\"}", node.toString());
					break;
				default:
					assertTrue(false);
			}
		};
		_parseTest(true, false, lookups, 3, validate);
		_parseTest(false, false, lookups, 3, validate);
	}

	@Test
	public void parseTest09() throws Exception {
		String[][] lookups = {
			{"tree", "branch3", "leaf30[2]"},
			{"values[]", "config", "hosts[1]", "id"},
			{"values[]", "config", "hosts[1]", "struc", "value2"}
		};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			switch (seq) {
				case 0:
					if (idx == 0) assertEquals("{\"id\":303,\"msg\":\"tea\"}", node.toString());
					break;
				case 1:
					if (idx == 1)
						assertEquals("002", val);
					else if (idx == 2)
						assertEquals("{\"msg\":\"i'm/fine/thanks\"}", node.toString());
					break;
				case 2:
					if (idx == 1)
						assertEquals("004", val);
					else if (idx == 2)
						assertEquals("{\"msg\":\"i'm/fine/too\"}", node.toString());
					break;
				default:
					assertTrue(false);
			}
		};
		_parseTest(true, false, lookups, 5, validate);
		_parseTest(false, false, lookups, 5, validate);
	}

	@Test
	public void parseTest10() throws Exception {
		String[][] lookups1 = {
			{"tree", "branch4", "leaf40[0][2]"},
			{"tree", "branch4", "leaf40[2][]"},
			{"tree", "branch5", "leaf50[1][1]", "p"},
			{"values[]", "config", "hosts[2]", "id"}
		};
		String[][] lookups2 = {
			{"tree", "branch4", "leaf40[0][2]"},
			{"tree", "branch4", "leaf40[2][]"},
			{"tree", "branch5", "leaf50[1][1]", "p"},
			{"values[2]", "config", "hosts[2]", "id"}
		};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			switch (idx) {
				case 0:
					assertEquals("0|2", val);
					break;
				case 1:
					assertTrue(node.isArray());
					assertEquals("[\"2|0\",\"2|1\",\"2|2\"]", node.toString());
					break;
				case 2:
					assertEquals("?", val);
					break;
				case 3:
					assertEquals("005", val);
					break;
				default:
					assertTrue(false);
			}
		};
		_parseTest(true, false, lookups1, 4, validate);
		_parseTest(false, false, lookups1, 4, validate);
		_parseTest(true, false, lookups2, 4, validate);
		_parseTest(false, false, lookups2, 4, validate);
	}

	@Test
	public void parseTest11() throws Exception {
		String[][] lookups = {
			{"tree", "branch3", "leaf30[]"},
			{"tree", "branch4", "leaf40[1][]"},
			{"keys[]"}
		};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			assertTrue(node.isArray());
			switch (idx) {
				case 0:
					assertEquals("[{\"id\":301,\"msg\":\"Let's\"},{\"id\":302,\"msg\":\"drink\"},{\"id\":303,\"msg\":\"tea\"}]", node.toString());
					break;
				case 1:
					assertEquals("[\"1|0\",\"1|1\",\"1|2\"]", node.toString());
					break;
				case 2:
					assertEquals("[\"id\",\"name\",\"scope\"]", node.toString());
					break;
				default:
					assertTrue(false);
			}
		};
		_parseTest(true, false, lookups, 3, validate);
		_parseTest(false, false, lookups, 3, validate);
	}

	@Test
	public void parseTest12() throws Exception {
		String[][] lookups = {
			{"tree", "branch4", "leaf40[0]"}, // NOTE: this does not match
			{"tree", "branch4", "leaf40[1][2]"},
			{"tree", "branch4", "leaf40[2][]"},
			{"tree", "branch5", "leaf50[][2]", "p"}
		};
		String[] expects = {"yum", "yat", "ding"}, conv = {};
		ArrayList<String> count = new ArrayList<>();
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			switch (idx) {
				// case 0: // no match
				// 	break;
				case 1:
					assertEquals("1|2", val);
					break;
				case 2:
					assertEquals("[\"2|0\",\"2|1\",\"2|2\"]", node.toString());
					break;
				case 3:
					count.add((String) val);
					break;
				default:
					assertTrue(false);
			}
		};
		_parseTest(true, false, lookups, 5, validate);
		assertArrayEquals(expects, count.toArray(conv));

		count.clear();
		_parseTest(false, false, lookups, 5, validate);
		assertArrayEquals(expects, count.toArray(conv));
	}

	@Test
	public void parseTest13() throws Exception {
		String[][] lookups = {
			{"tree", "branch4", "leaf40[]"},
			{"tree", "branch5", "leaf50[][]"},
		};
		ArrayList<Object> count = new ArrayList<>();
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			switch (idx) {
				case 0:
					assertEquals("[[\"0|0\",\"0|1\",\"0|2\"],[\"1|0\",\"1|1\",\"1|2\"],[\"2|0\",\"2|1\",\"2|2\"]]", node.toString());
					break;
				case 1:
					count.add(node.toString());
					break;
				default:
					assertTrue(false);
			}
		};
		_parseTest(true, false, lookups, 4, validate);
		_parseTest(false, false, lookups, 4, validate);
		assertTrue(count.contains("[{\"r\":0,\"c\":0,\"p\":\"duck\"},{\"r\":0,\"c\":1,\"p\":\"haan\"},{\"r\":0,\"c\":2,\"p\":\"yum\"}]"));
		assertTrue(count.contains("[{\"r\":1,\"c\":0,\"p\":\"cha\"},{\"r\":1,\"c\":1,\"p\":\"?\"},{\"r\":1,\"c\":2,\"p\":\"yat\"}]"));
		assertTrue(count.contains("[{\"r\":2,\"c\":0,\"p\":\"ding\"},{\"r\":2,\"c\":1,\"p\":\"yat\"},{\"r\":2,\"c\":2,\"p\":\"ding\"}]"));
		assertEquals(6, count.size());
	}

	@Test
	public void parseTest14() throws Exception {
		String[][] lookups = {
			{"tree", "branch2", "leaf20"},
			{"tree", "branch2", "leaf22"},
			{"mixed", "first[][][1]", "x"},
			{"mixed", "first[][][1]", "y"},
			{"mixed", "first[][][1]", "z"},
			{"mixed", "first[][][1]", "val"},
			{"mixed", "bridge", "msg"},
			{"mixed", "second[][1]", "x"},
			{"mixed", "second[][1]", "y"},
			{"mixed", "second[][1]", "val"}
		};
		String[][] expects = {
			{"I'm", "too", null, null, null, null, null, null, null, null},
			{null, null, null, null, null, "is", null, null, null, null},
			{null, null, null, null, null, "top", null, null, null, null},
			{null, null, null, null, null, "message", null, null, null},
			{null, null, null, null, null, "reading", null, null, null},
			{null, null, null, null, null, "are", null, null, null},
			{null, null, null, null, null, "READING", null, null, null},
			{null, null, null, null, null, null, "{\"type\":\"obj\",\"val\":\"i\"}", null, null},
			{null, null, null, null, null, null, null, null, null, "get"},
			{null, null, null, null, null, null, null, null, null, "now"}
		};
		Assert validate = (idx, seq, token, key, curr, val, node) -> {
			if (seq == 7 && idx == 6)
				assertEquals(expects[seq][idx], node.toString());
			else if (expects[seq][idx] != null)
				assertEquals(expects[seq][idx], val);
		};
		_parseTest(true, false, lookups, 33, validate);
		_parseTest(false, false, lookups, 33, validate);
	}
}
