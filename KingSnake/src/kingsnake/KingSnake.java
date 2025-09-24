package kingsnake;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;

//*
record Tile(int x, int y, byte d) {
	public String toString() {
		return "("+x+", "+y+") @"+d;
	}
	public boolean equals(Object object) {
		if (object == null || object.getClass() != this.getClass())
			return false;
		Tile obj = (Tile)object;
		return (x == obj.x && y == obj.y);
	}
}//*/
class DisplayBox extends JFrame {
	private static final long serialVersionUID = 1L;
	static JFrame f;
	static JTextPane t;
	public static void open(int size) {
		f = new JFrame("KingSnake");
		f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		t = new JTextPane();;
		t.setEditable(false);
		t.setFont(new Font("Courier New", Font.PLAIN, 10));
		t.setBackground(Color.BLACK);
		t.setForeground(Color.WHITE);
		JPanel p = new JPanel();
		f.setLayout(new BorderLayout());
		StyledDocument doc = t.getStyledDocument();//Manually set the size of the board for later
		t.setText(" ".repeat(size*4-1)+"\n".repeat(size-1));
		SimpleAttributeSet attributes = new SimpleAttributeSet();
		StyleConstants.setLineSpacing(attributes, -0.1f);
    	doc.setParagraphAttributes(0, doc.getLength(), attributes, false);
		p.add(t);
		f.add(p, BorderLayout.CENTER);
		f.pack();
		f.setVisible(true);
	}
	public static void setText(final String text) {
        SwingUtilities.invokeLater(() -> {
            t.setText(text);
        });
    }
}
class Node {
	int x, y, step;
	final byte dir;
	double f, g, h;
	final Node parent;
	boolean checked = false;
	Node(int x, int y, byte dir, double f, double g, double h, Node parent) {
		this.x = x;
		this.y = y;
		this.dir = dir;
		this.f = f;
		this.g = g;
		this.h = h;
		this.parent = parent;
		this.step = parent==null?0:parent.step+1;
	}
	public String toString() {
		return "("+x+", "+y+") @"+dir;
	}
	public int hashCode() {
		int hash = 7;
		hash += x;
		hash *= 31;
		hash += y;
		return hash;
	}
	public boolean equals(Object object) {
		if (object == null || object.getClass() != this.getClass())
			return false;
		Node obj = (Node)object;
		return (this.x == obj.x && this.y == obj.y);
	}
	public Node containsPoint(int x, int y) {
		if (this.x == x && this.y == y) {
			return this;
		}
		if (parent != null) {
			return parent.containsPoint(x, y);
		}
		return null;
	}
}
class Tools {
	public final static Comparator<Node> fStar = new Comparator<>() {
		public int compare(Node node1, Node node2) {
			return Double.compare(node2.f, node1.f);
	    }
	};
	public final static Comparator<Node> fStarB = new Comparator<>() {
		public int compare(Node node1, Node node2) {
			return Double.compare(node1.f, node2.f);
	    }
	};
	static long lastCheck = System.nanoTime();
	public static void startbenchmark() {
		lastCheck = System.nanoTime();
	}
	public static void benchmark() {
		System.out.println((System.nanoTime()-lastCheck)/1000);
	}
	public static char segmentShapeA(int segmentA, int segmentB) {
		String[] charSet = {
		//   ╴╵╶╷
			" ┘─┐",
			"┘╵└│",
			"─└╶┌",
			"┐│┌╷",
		};
		return charSet[segmentA].charAt(segmentB);
	}
	public static char segmentShapeB(int segmentA, int segmentB) {
		String[] charSet = {
		//   ╴╵╶╷
			" ╝═╗",
			"╝ ╚║",
			"═╚ ╔",
			"╗║╔ ",
		};
		return charSet[segmentA].charAt(segmentB);
	}
	public static boolean[][] clone(boolean[][] array) {
		boolean[][] output = array.clone();
		for (int a = 0; a < array.length; a++) {
			output[a] = array[a].clone();
		}
		return output;
	}
	public static int[][] getAdjacentTiles(int x, int y, byte dir) {
		//return null; //Expressed in format {x1, y1, x2, y2}
		switch (dir) {
		case (byte)0: //(1, 1, 0):  leftmost = 0, 1  rightmost = 0, 0
			return new int[][] {{x-1, y}, {x-1, y-1}};
		case (byte)1: //(1, 1, 1):  leftmost = 0, 0  rightmost = 1, 0
			return new int[][] {{x-1, y-1}, {x, y-1}};
		case (byte)2: //(1, 1, 2):  leftmost = 1, 0  rightmost = 1, 1
			return new int[][] {{x, y-1}, {x, y}};
		case (byte)3: //(1, 1, 3):  leftmost = 1, 1  rightmost = 0, 1
			return new int[][] {{x, y}, {x-1, y}};
		}
		return null;
	}
	public static int measureTri(int x1, int y1, int x2, int y2, int x3, int y3) {
		return Math.abs(x2-x1)+Math.abs(y2-y1)+Math.abs(x3-x2)+Math.abs(y3-y2);
	}
	public static int measureBlock(int x1, int y1, int x2, int y2) {
		return Math.abs(x2-x1)+Math.abs(y2-y1);
	}
}
class Board {
	static boolean speedThrottle = false;
	long nextLimit = System.currentTimeMillis();
	long nextPossibleRefresh = System.currentTimeMillis();
	long currentSpeed = -1;
	int maxNodeCache = 1000;
	boolean idiotMode = false;
	int canGoStupid = 0;
	final int dimension;
	Path activePath;
	Element[][] gameboard;
	Snake snakehead;
	Egg egg = null;
	private Queue<Byte> qPath = new LinkedList<>();
	boolean gameOver = false;
	Board(int dimension) {
		if (dimension%2==1)
			throw new IllegalArgumentException();
		this.dimension = dimension;
		activePath = new Path(dimension, this);
		snakehead = new Snake(0, 0, 2, 1, null);
		gameboard = new Element[dimension][dimension];
		gameboard[0][0] = snakehead;
	}
	public void play(long interval) {
		play(interval, 1000);
	}
	public void play(long interval, int intelligence) {
		eggDrop();
		DisplayBox.open(dimension);
		nextLimit = System.currentTimeMillis();
		nextPossibleRefresh = System.currentTimeMillis();
		ScheduledExecutorService executor = Executors.newScheduledThreadPool(1);
		Runnable runGame = new Runnable() {
		    public void run() {
		    	if (speedThrottle) {
		    		nextLimit = System.currentTimeMillis()+interval;
		    	}
		    	String[] gameDisplay = display();
		    	String[] pathDisplay = activePath.display();
		    	//String fullDisplay = "\n"+qPath.size()+"\t"+idiotMode+"\t"+canGoStupid+"\n";
		    	
		    	String fullDisplay = "";
		    	for (int y = 0; y < dimension; y++) {
		    		fullDisplay+=gameDisplay[y]+"┃"+pathDisplay[y]+"\n";
		    	}
		    	//System.out.print(fullDisplay);
		    	if (System.currentTimeMillis()>=nextPossibleRefresh) {
		    		DisplayBox.setText(fullDisplay.stripTrailing());
		    		nextPossibleRefresh = System.currentTimeMillis()+10;
		    	}
		    	if (canGoStupid>0 && shouldAvoidBisect()) {
		    		idiotMode = true;
		    	}
				snakeLock();
	    		Node path = starPathfinder(snakehead.x, snakehead.y);
	    		if (path != null) {
	    			if (idiotMode) {
	    				if (canGoStupid>0)
	    					canGoStupid--;
	    			} else {
		    			qPath.clear();
		    			setPath(activePath.extract(path));
	    			}
	    		} else {
	    			idiotMode = false;
	    		}
		    	if (!qPath.isEmpty()) {
			    	advance();
		    	} else {
		    		idiotMode = false;
		    		move();
		    	}
		    	if (gameOver) {
		    		System.out.println("Game Over!");
		    		gameDisplay = display();
		        	pathDisplay = activePath.display();
		        	
		        	fullDisplay = "";
		        	for (int y = 0; y < dimension; y++) {
		        		fullDisplay+=gameDisplay[y]+"┃"+pathDisplay[y]+"\n";
		        	}
		        	DisplayBox.setText(fullDisplay.stripTrailing());
		        	executor.shutdown();
		        }
		    }
		};
		if (speedThrottle) {
			executor.scheduleAtFixedRate(runGame, 500, interval, TimeUnit.MILLISECONDS);
		} else {
			executor.scheduleWithFixedDelay(runGame, 500, interval, TimeUnit.MILLISECONDS);//default was 100
		}
	}
	public String[] display() {
		String[] output = new String[dimension];
		for (int y = 0; y < dimension; y++) {
			output[y]="";
			for (int x = 0; x < dimension; x++) {
				if (gameboard[x][y] != null) {
					if (gameboard[x][y] instanceof Egg) {
						//output[y]+="⍟";
						output[y]+="O";
						if (x < dimension-1)
							output[y]+=" ";
					} else if (gameboard[x][y] instanceof Snake) {
						Snake segment = (Snake)gameboard[x][y];
						Snake segment2 = null;
						if (x < dimension-1 && gameboard[x+1][y] instanceof Snake) {
							segment2 = (Snake)gameboard[x+1][y];
						}
						if (gameboard[x][y]==snakehead) {
							//output[y]+="▣";
							output[y]+="S";
						} else
							output[y]+=Tools.segmentShapeB(segment.dir1, segment.dir2);
						if (segment2!=null && (segment.dir1 == 2 || segment.dir2 == 2) && (segment2.dir1 == 0 || segment2.dir2 == 0)) {
							output[y]+="═";
						} else if (x < dimension-1)
							output[y]+=" ";
					}
				} else {
					//System.out.print("  ");
					output[y]+=" ";
					if (x < dimension-1)
						output[y]+=" ";
				}
			}
			//System.out.println();
		}
		return output;
	}
	public void eggDrop() {
		canGoStupid = dimension*3;
		if (egg == null) {
			egg = new Egg(-1, -1, this);
		}
		Random rand = new Random();
		int index = rand.nextInt(dimension*dimension-snakehead.segment);
		for (int y = 0; y < dimension; y++) {
			for (int x = 0; x < dimension; x++) {
				if (gameboard[x][y] == null) {
					if (index == 0) {
						if (egg.x >= 0) {
							gameboard[egg.x][egg.y] = null; 
						}
						egg.x = x;
						egg.y = y;
						gameboard[x][y] = egg;
						return;
					}
					index--;
				}
			}
		}
		gameOver = true;
	}
	public int nodeDistance(int x, int y) {
		//return Tools.measureTri(snakehead.x, snakehead.y, egg.x, egg.y, x, y); //Usually works, but can fail if eggs spawn along path (reduces distance)
		return Tools.measureBlock(snakehead.x, snakehead.y, egg.x, egg.y);
	}
	public boolean snakeTooBig(int x, int y) {
		if ((gameboard[x][y]!=null && gameboard[x][y]!=snakehead && gameboard[x][y].getSize()>nodeDistance(x, y)) ||
			(gameboard[x+1][y]!=null && gameboard[x+1][y]!=snakehead && gameboard[x+1][y].getSize()>nodeDistance(x+1, y)) ||
			(gameboard[x][y+1]!=null && gameboard[x][y+1]!=snakehead && gameboard[x][y+1].getSize()>nodeDistance(x, y+1)) ||
			(gameboard[x+1][y+1]!=null && gameboard[x+1][y+1]!=snakehead && gameboard[x+1][y+1].getSize()>nodeDistance(x+1, y+1))) {
			return true;
		}
		return false;
	}
	public double snakeWeight(int x, int y, int limit) {
		for (byte nD = 0; nD < 4; nD++) {
			int dx = x+(nD-1)%2;
			int dy = y+(nD-2)%2;
			if (idiotMode && !inBounds(dx, dy)) {
				return -5.0;
			}
			if ((!idiotMode && !inBounds(dx, dy)) || (gameboard[dx][dy]!=null) && gameboard[dx][dy].getSize() > limit) {
				return idiotMode?1.0:0.75;
			}
		}
		return 0.0;
	}
	public boolean inBounds(int x, int y) {
		return x >= 0 && y >= 0 && x < dimension && y < dimension;
	}
	public boolean shouldAvoidBisect() {
		if (snakehead.segment > Tools.measureBlock(snakehead.x, snakehead.y, egg.x, egg.y)*1.5)// && Tools.measureBlock(snakehead.x, snakehead.y, egg.x, egg.y) > dimension/2)
			return false;
		if (snakehead.dir1 == 0 && 
				snakehead.y == dimension-1 && 
				snakehead.x > 1 && 
				snakehead.x < dimension-1) {
			//return egg.y == 0 || egg.x == dimension-1 || (egg.y == dimension-1 && egg.x > snakehead.x);
			return !(egg.x == 0) && !(egg.y == dimension-1 && egg.x < snakehead.x);
		}
		if (snakehead.dir1 == 1 && 
				snakehead.x == 0 && 
				snakehead.y > 1 && 
				snakehead.y < dimension-1) {
			//return egg.x == dimension-1 || egg.y == dimension-1 || (egg.x == 0 && egg.y > snakehead.y);
			return !(egg.y == 0) && !(egg.x == 0 && egg.y < snakehead.y);
		}
		if (snakehead.dir1 == 2 && 
				snakehead.y == 0 && 
				snakehead.x < dimension-2 && 
				snakehead.x > 0) {
			//return egg.y == dimension-1 || egg.x == 0 || (egg.y == 0 && egg.x < snakehead.x);
			return !(egg.x == dimension-1) && !(egg.y == 0 && egg.x > snakehead.x);
		}
		if (snakehead.dir1 == 3 && 
				snakehead.x == dimension-1 && 
				snakehead.y < dimension-2 && 
				snakehead.y > 0) {
			//return egg.x == 0 || egg.y == 0 || (egg.x == dimension-1 && egg.y < snakehead.y);
			return !(egg.y == dimension-1) && !(egg.x == dimension-1 && egg.y > snakehead.y);
		}
		return false;
	}
	public void move() {
		for (byte nD = 0; nD < 4; nD++) {
			if (snakehead.dir1 != ((nD+2)&3)) {//Using bitwise &3 instead of %4 since all outputs should be positive
				int[][] checkTiles = Tools.getAdjacentTiles(snakehead.x, snakehead.y, nD);
				if (!activePath.getSector(checkTiles[0][0],checkTiles[0][1]) && activePath.getSector(checkTiles[1][0],checkTiles[1][1])) {
					move(nD);
					return;
				}
			}
		}
	}
	public void setPath(byte[] dPath) {
		qPath.clear();
		for (byte b : dPath) {
			qPath.add(b);
		}
	}
	public void advance() {
		move(qPath.poll());
	}
	public void move(int dir) {
		if (gameOver) {
			return;
		}
		int x = snakehead.x+(dir-1)%2;
		int y = snakehead.y+(dir-2)%2;
		if (x < 0 || y < 0 || x > dimension-1 || y > dimension-1) {
			gameOver = true;
			return;
		}
		if (gameboard[x][y]!=null) {
			if (gameboard[x][y].collide(snakehead)) {
				gameOver = true;
				return;
			}
		}
		snakehead.dir1 = dir;
		Snake newhead = new Snake(x, y, dir, snakehead.segment, snakehead);
		gameboard[x][y] = newhead;
		Snake end = snakehead.move(snakehead.segment-1);
		snakehead = newhead;
		if (end != null && gameboard[end.x][end.y] == end) {
			gameboard[end.x][end.y]=null;
		}
	}
	public void snakeLock() {
		for (int y = 0; y < dimension-1; y++) {
			for (int x = 0; x < dimension-1; x++) {
				if (snakeTooBig(x, y)) {
					activePath.locks[x][y] = true;
					//System.out.print("X");
				} else {
					//System.out.print(" ");
				}
			}
			//System.out.println();
		}
	}
	//public Node starPathfinder() {
	public Node starPathfinder(int x, int y) {
		PriorityQueue<Node> checklist = new PriorityQueue<>(Tools.fStarB);
		//checklist.add(new Node(x, y, (byte)snakehead.dir1, 0, 0, 1, null, activePath));
		checklist.add(new Node(x, y, (byte)snakehead.dir1, 0, 0, 1, null));
		Path testPath = new Path(activePath);
		Path knownPath = new Path(activePath);
		Node bestResult = checklist.peek();
		int bestResultLength = activePath.distanceToEgg(snakehead.x, snakehead.y);
		//double idiotCheck = Tools.measureBlock(snakehead.x, snakehead.y, egg.x, egg.y);
		while(!checklist.isEmpty() && (speedThrottle?(System.currentTimeMillis()<nextLimit):checklist.size()<maxNodeCache)) {
			Node active = checklist.poll();
			if (active.h <= 0.0) {
				//(idiotMode && active.f < (idiotCheck)) || 
				if (activePath.construct(active)) {
					activePath.purgeLocks();
					return active;
				}
				activePath.copy(testPath);
			}
			int x2 = active.x;
			int y2 = active.y;
			knownPath.copy(activePath);
			knownPath.construct(active);
			testPath.copy(knownPath);
			for (byte nD = 0; nD < 4; nD++) {
				if (((active.dir+2)&3) != nD) {//&3 == %4 in this case
					int x3 = x2+(nD-1)%2;
					int y3 = y2+(nD-2)%2;
					if (inBounds(x3, y3) && (active.containsPoint(x3, y3) == null) && 
							(gameboard[x3][y3] == null || gameboard[x3][y3].getSize()<=active.step+1)) {
						boolean buildable = testPath.constructSingle(x2, y2, nD);
						if (buildable) {
							Node nd = new Node(x3, y3, nD, 0, active.g+1, 0, active);
							nd.step = active.step+1;
							nd.h = Tools.measureBlock(x3, y3, egg.x, egg.y)-snakeWeight(x3, y3, nd.step);
							nd.f = nd.g + nd.h;
							checklist.add(nd);
							int pathLength;
							if (idiotMode) {
								pathLength = (int) nd.f;
							} else {
								pathLength = testPath.distanceToEgg(x3, y3);
							}
							if (pathLength < bestResultLength) {
								bestResultLength = pathLength;
								bestResult = nd;
							}
						}
						testPath.copy(knownPath);
					}
				}
			}
			//knownPath.purgeLocks();
			if (checklist.size()==1) {
				break;
			}
		}
		if (activePath.construct(bestResult)) {
			//System.out.println(activePath.distanceToEgg(snakehead.x, snakehead.y));
			activePath.purgeLocks();
			return bestResult;
		}
		//System.out.println("Collision Detected");
		activePath.copy(testPath);
		return null;
	}
}
class Path {
	final int dimension;
	final int expectedLength;
	boolean[][] tiles;
	boolean[][] locks;
	final Board sourceBoard;
	Path(int dimension) {
		this(dimension, null);
	}
	Path(int dimension, Board sourceBoard) {
		if (dimension%2==1)
			throw new IllegalArgumentException();
		this.dimension = dimension;
		this.tiles = new boolean[dimension-1][dimension-1]; //0 is outside, 1 is inside
		this.locks = new boolean[dimension-1][dimension-1];
		this.expectedLength = (dimension-1)+(dimension/2)*(dimension - 2);
		this.sourceBoard = sourceBoard;
		fillSpiral();
	}
	Path(Path source) {
		this.dimension = source.dimension;
		this.expectedLength = source.expectedLength;
		this.tiles = Tools.clone(source.tiles);
		this.locks = Tools.clone(source.locks);
		this.sourceBoard = source.sourceBoard;
	}
	public void fillDefault() {
		for (int y = 0; y < dimension-1; y++) {
			for (int x = 0; x < dimension-1; x++) {
				if (y == 0 || x%2 == 0) {
					tiles[x][y]=true;
				}
			}
		}
	}
	public void fillSpiral() {
		int x = 0;
		int y = -1;
		int dir = 3;
		int lRem = (dimension*dimension/2)-1;
		for (int i = 0; i < lRem; i++) {
			x += (dir-1)%2;
			y += (dir-2)%2;
			tiles[x][y] = true;
			if (oob(x+(dir-1)%2, y+(dir-2)%2) ||
					(!oob(x+((dir-1)%2)*2, y+((dir-2)%2)*2) && tiles[x+((dir-1)%2)*2][y+((dir-2)%2)*2])) {
				dir = (dir-1)&3;//&3 == positive %4
			}
		}
	}
	public boolean oob(int x, int y) {
		return (x < 0 || y < 0 || x > dimension - 2 || y > dimension - 2);
	}
	public void copy(Path source) {
		this.tiles = Tools.clone(source.tiles);
		this.locks = Tools.clone(source.locks);
	}
	public void release() {
		for (boolean[] a : locks) {
			Arrays.fill(a, false);
		}
	}
	public void displayCells() {
		for (int y = 0; y < dimension-1; y++) {
			for (int x = 0; x < dimension-1; x++) {
				System.out.print(tiles[x][y]?"1":"0");
			}
			System.out.println();
		}
	}
	public boolean getSector(int x, int y) {
		if (x < 0 || y < 0 || x > dimension-2 || y > dimension-2)
			return false;
		return tiles[x][y];
	}
	public void purgeLocks() {
		for (boolean[] l: locks) {
			Arrays.fill(l, false);
		}
	}
	public int distanceToEgg(int x, int y) {
		Egg egg = sourceBoard.egg;
		int distance = 0;
		while (!(x == egg.x && y == egg.y) && distance < dimension*dimension) {
			for (byte d = 0; d < 4; d++) {
				int[][] sides = Tools.getAdjacentTiles(x, y, d);
				if (!getSector(sides[0][0],sides[0][1]) && getSector(sides[1][0],sides[1][1])) {
					x += (d-1)%2;
					y += (d-2)%2;
					distance++;
					if (sourceBoard.gameboard[x][y]!=null && sourceBoard.gameboard[x][y].getSize()>distance)
						return Integer.MAX_VALUE;
					break;
				}
			}
		}
		return distance;
	}
	public String[] display() {
		String[] output = new String[dimension];
		boolean xList;
		boolean[] yList = new boolean[dimension];
		boolean[] nextX = new boolean[dimension];
		boolean nextY;
		int[] segment = new int[4];
		int segPoint;
		for (int y = 0; y < dimension; y++) {
			output[y]="";
			xList = false;
			nextY = false;
			for (int x = 0; x < dimension; x++) {
				Arrays.fill(segment, 0);
				segPoint = 0;
				if (nextX[x]) //Vertical connector if tile above extends down
					segment[segPoint++] = 1;
				if (nextY) //Horizontal connector if left tile extends right
					segment[segPoint++] = 0;
				if (x < dimension - 1) {
					if (yList[x] != getSector(x, y)) {
						segment[segPoint++] = 2;
						nextY = true;
					} else nextY = false;
				} else
					nextY = false;
				if (y < dimension - 1) {
					if (xList != getSector(x, y)) {
						segment[segPoint++] = 3;
						nextX[x] = true;
					} else nextX[x] = false;
				}
				xList = getSector(x, y);
				yList[x] = xList;
				//System.out.print(Tools.segmentShapeA(segment[0], segment[1])+(nextY?"─":" "));
				output[y] += Tools.segmentShapeA(segment[0], segment[1])+(nextY?"─":" ");
			}
			//System.out.println();
		}
		return output;
	}
	public boolean isRestricted(int x, int y) {
		return (x < 0 || y < 0 || x > dimension - 2 || y > dimension - 2 ||
				((x == 0 || x == dimension - 2) && (y == 0 || y == dimension - 2)) ||
				locks[x][y]);
	}
	public boolean canRotate(int x, int y) {
		if (isRestricted(x, y))
			return false;
		return ((x > 0?getSector(x-1, y):false) == (x < dimension-1?getSector(x+1, y):false) &&
			(y > 0?getSector(x, y-1):false) == (y < dimension-1?getSector(x, y+1):false) &&
			(x > 0?getSector(x-1, y):false) != (y > 0?getSector(x, y-1):false));
	}
	public boolean rotate(int x, int y) {
		if (canRotate(x, y)) {
			tiles[x][y] ^= true;
			return true;
		}
		return false;
	}
	public boolean rotateTrack(Node nd) {
		if (nd.parent == null || nd.checked)
			return false;
		if (rotate(nd.x, nd.y)) {
			return true;
		}
		return rotateTrack(nd.parent);
	}
	public boolean rotateRecursive(int x, int y, byte dir, boolean inside, int depth) {
		//System.out.println(x+" "+y+" "+dir);
		if (getSector(x, y) == inside) {
			return true;
		}
		if (isRestricted(x, y)) {//If must be rotated but is not allowed, chain fails
			return false;
		}// || (sourceBoard!=null && sourceBoard.snakeTooBig(x, y))
		if (rotate(x, y)) {
			return starRepair(x, y);
		}
		if (depth == 0) {
			return false;
		}// p
		//!p!p
		//  p
		boolean polarity = (dir%2 == 1) == getSector(x-(dir-1)%2, y-(dir-2)%2);//When vertical, polarity is maintained, otherwise inverted
		int[][] tempLocks = new int[4][2];
		int lockIndex = 0;
		for (byte d = 0; d < 4; d++) {
			if (d == ((dir+2)&3)) {//&3 == %4
				continue;
			}
			int x2 = x+(d-1)%2;
			int y2 = y+(d-2)%2;
			if (!rotateRecursive(x2, y2, d, (d%2 == 1) == polarity, depth-1)) {
				return false;
			}
			if (!isRestricted(x2, y2) && !locks[x2][y2]) {
				tempLocks[lockIndex++] = new int[] {x2, y2};
				locks[x2][y2]=true;
			}
		}
		for (int i = 0; i < lockIndex; i++) {
			locks[tempLocks[i][0]][tempLocks[i][1]] = false;
		}
		if (getSector(x, y) == inside) {
			return true;
		}
		//rotate(x, y);
		//return starRepair(x, y);
		return rotate(x, y) && starRepair(x, y);
	}
	public int length() {
		HashSet<Tile> checkedTiles = new HashSet<>();
		Queue<Tile> toCheck = new LinkedList<>();
		Tile seed = new Tile(0, 0, (byte)2);
		checkedTiles.add(seed);
		toCheck.add(seed);
		while (!toCheck.isEmpty()) {
			Tile active = toCheck.poll();
			int x = active.x();
			int y = active.y();
			for (byte nD = 0; nD < 4; nD++) {
				int x2 = x+(nD-1)%2;
				int y2 = y+(nD-2)%2;
				if (active.d() != (nD+2)%4 && getSector(x2, y2)) {
					Tile a = new Tile(x2, y2, nD);
					if (!checkedTiles.contains(a)) {
						checkedTiles.add(a);
						toCheck.add(a);
					} else {
						return checkedTiles.size();
					}
				}
			}
		}
		return checkedTiles.size();
	}
	private int encDistance(int x1, int y1, int x2, int y2) {
		return Math.abs(x1-x2)+Math.abs(y1-y2);
	}
	public boolean starEnclose(int x, int y, byte dir) {
		int fx = x-(dir-1)%2;
		int fy = y-(dir-2)%2;
		PriorityQueue<Node> checklist = new PriorityQueue<>(Tools.fStarB);
		checklist.add(new Node(x, y, dir, 0, 0, 1, null));
		while(!checklist.isEmpty()) {
			Node active = checklist.poll();
			if (active.h == 0.0 || checklist.isEmpty()) {
				if (rotateTrack(active)) {
					return true;
				}
				if (active.h == 0.0) {
					return false;
				}
			}
			int x2 = active.x;
			int y2 = active.y;
			for (int nD = 0; nD < 4; nD++) {
				if (((active.dir+2)&3) != nD) {//&3 == %4
					int x3 = x2+(nD-1)%2;
					int y3 = y2+(nD-2)%2;
					if (getSector(x3, y3)) {
						Node nd = new Node(x3, y3, (byte)nD, 0, active.g+1, 0, active);
						checklist.add(nd);
						nd.h = encDistance(fx, fy, x3, y3);
						nd.f = nd.g+nd.h;
						//System.out.println(x3+" "+y3);
					}
				}
			}
		}
		return false;
	}
	private int escDistance(int x, int y) {
		int x2 = x+1;
		int y2 = y+1;
		return Math.min(Math.min(x2, y2), Math.min(dimension - x2, dimension - y2));
	}
	public boolean starEscape(int x, int y, byte dir) {
		PriorityQueue<Node> checkA = new PriorityQueue<>(Tools.fStarB);
		checkA.add(new Node(x, y, dir, 0, 0, 1, null));
		PriorityQueue<Node> checkB = new PriorityQueue<>(Tools.fStarB);
		checkB.add(new Node(x, y, (byte)((dir+2)&3), 0, 0, 1, null));//&3 == %4
		PriorityQueue<Node> ptr;
		HashSet<Node> junctions = new HashSet<>();
		Node active;
		Node completed = null;
		while (!checkA.isEmpty() && !checkB.isEmpty()) { //Exit when both lists are empty
			if (checkB.isEmpty() || (checkB.peek().g) >= (checkA.isEmpty()?Double.MAX_VALUE:checkA.peek().g)) { //Pick lowest f of each list
				ptr = checkA;
				//System.out.println("A: "+active.x+", "+active.y+" "+active.f);
			} else {
				ptr = checkB;
				//System.out.println("B: "+active.x+", "+active.y+" "+active.f);
			}
			active = ptr.poll();
			if (junctions.contains(active)) {//Paths collided
				//System.out.println("Junction reached");
				Node foundJunction = active;
				if (rotateTrack(active)) {//When the other path is hit, immediately backsolve from collision point
					return true;
				}
				if (completed != null) {//If a valid exit path has been found by the other path, backsolve it from point
					active = completed.containsPoint(foundJunction.x, foundJunction.y);
					if (active != null) {
						return rotateTrack(active);
					}
				} else {//Otherwise find whatever path contains the point, and backsolve there
					if (ptr == checkA) {
						ptr = checkB;
					} else {
						ptr = checkA;
					}
					while (!ptr.isEmpty()) {
						active = ptr.poll().containsPoint(foundJunction.x, foundJunction.y);
						if (active != null) {
							return rotateTrack(active);
						}
					}
				}
				System.out.println("ERROR: This should never be reached");
				return false;
			}
			//*/
			if (active.h == 0.0 && completed == null) { //Case handled: both paths escape graph
				completed = active;
				ptr.clear();
				continue;
			}
			if (active.h == 0.0 || ptr.isEmpty()) {
				//System.out.println("Backsolving");
				if (rotateTrack(active)) {
					return true;
				}
				if (active.h == 0.0) {
					return rotateTrack(completed);
				}
			}
			int x2 = active.x;
			int y2 = active.y;
			int c = 0;
			for (int nD = 0; nD < 4; nD++) {
				if (((active.dir+2)&3) != nD) {//&3 == %4
					int x3 = x2+(nD-1)%2;
					int y3 = y2+(nD-2)%2;
					if (!getSector(x3, y3)) {
						Node nd = new Node(x3, y3, (byte)nD, 0, active.g+1, 0, active);
						ptr.add(nd);
						nd.h = escDistance(x3, y3);
						nd.f = nd.g+nd.h;
						c++;
						//System.out.println(x3+", "+y3+" F: "+nd.f+" G: "+nd.g+" H: "+nd.h);
					}
				}
			}//*
			if (c > 1) {
				junctions.add(active);
			}//*/
		}
		return false;
	}
	public boolean starRepair(int x, int y) {
		if (getSector(x, y)) {
			//System.out.println("A: "+x+", "+y);
			//display();
			if (getSector(x-1, y)) {
				return starEnclose(x, y, (byte)0);
			} else {
				return starEnclose(x, y, (byte)1);
			}
		} else {
			//System.out.println("B: "+x+", "+y);
			//display();
			if (!getSector(x-1, y)) {
				return starEscape(x, y, (byte)0);
			} else {
				return starEscape(x, y, (byte)1);
			}
		}
	}
	public byte[] extract(Node nPath) {
		byte[] output = new byte[nPath.step];
		while (nPath.step >= 1) {
			output[nPath.step-1] = nPath.dir;
			nPath = nPath.parent;
		}
		return output;
	}
	public boolean construct(Node nPath) {
		if (nPath.step < 1) {
			return true;
		}
		byte[] output = new byte[nPath.step];
		while (nPath.step >= 1) {//If step = 0, is starting location, store x/y. All greater:dir
			output[nPath.step-1] = nPath.dir;
			nPath = nPath.parent;
		}
		return construct(nPath.x, nPath.y, output);
	}
	public boolean construct(int x, int y, byte[] dPath) {
		//boolean polarity = false;
		int x2 = x;
		int y2 = y;
		for (int step = 0; step < dPath.length; step++) {
			if (!constructSingle(x2, y2, dPath[step])) {
				return false;
			}
			x2 += (dPath[step]-1)%2;
			y2 += (dPath[step]-2)%2;
		}
		//purgeLocks();
		return true;
	}
	public boolean constructSingle(int x, int y, byte direction) {
		int[][] coords = Tools.getAdjacentTiles(x, y, direction);
		if (!rotateRecursive(coords[0][0], coords[0][1], (byte)((direction-1)&3), false, 3))//&3 computes modulo w/o negative results
			return false;
		if (!isRestricted(coords[0][0],coords[0][1]))
			locks[coords[0][0]][coords[0][1]] = true;
		if (!rotateRecursive(coords[1][0], coords[1][1], (byte)((direction+1)&3), true, 3))
			return false;
		if (!isRestricted(coords[1][0],coords[1][1]))
			locks[coords[1][0]][coords[1][1]] = true;
		return true;
	}
}
abstract class Element {
	int x;
	int y;
	public boolean collide(Snake collider) {
		return false;
		//kill snake
	}
	public int getSize() {
		return -1;
	}
}
class Snake extends Element {//IMPORTANT: only allow jumping between nodes w/o building path when polarity is maintained (can't turn around)
	Snake nextPiece;		 //Leave out of initial implementation, can add jumping later
	int segment;
	int dir1; //Current moving direction, connects to next segment on activation
	int dir2; //Connection to previous segment
	Snake(int x, int y, int dir, int segment, Snake nextPiece) {
		this.x = x;
		this.y = y;
		this.dir1 = dir;
		this.dir2 = (dir+2)%4;
		this.segment = segment;
		this.nextPiece = nextPiece;
	}
	public Snake move(int size) {
		segment = size;
		if (segment == 0) {
			return this;
		}
		if (nextPiece != null) {
			Snake ref = nextPiece;
			if (segment == 1) {
				nextPiece = null;
			}
			return ref.move(size-1);
		}
		return null;
	}
	public boolean collide(Snake collider) {
		return segment > 1;
	}
	public int getSize() {
		return segment;
	}
}
class Egg extends Element {
	Board attachedBoard;
	Egg(int x, int y, Board attachedBoard) {
		this.x = x;
		this.y = y;
		this.attachedBoard = attachedBoard;
	}
	public boolean collide(Snake collider) {
		collider.segment++;
		if (collider.segment == attachedBoard.dimension*attachedBoard.dimension) {
			attachedBoard.gameOver = true;
			return true;
		}
		attachedBoard.eggDrop();
		return false;
	}
}
public class KingSnake {
	//*
	public static void main(String[] args) {
		Scanner userInput = new Scanner(System.in);
		while (true) {
			System.out.println("Enter run information as [BOARD_SIZE] [GAME_SPEED] [NODE STORAGE SIZE], without brackets:");
			String[] input = userInput.nextLine().split("\\s+");
			if (input.length != 3) {
				System.out.println("Run Failed: requires 3 arguments");
				continue;
			}
			String errorMessage = "Run Failed: board size must be a positive even integer";
			try {
				double arg0 = Double.parseDouble(input[0]);
				if (arg0 % 2 != 0 || (int) arg0 <= 0) {
					throw new NumberFormatException();
				}
				errorMessage = "Run Failed: game speed must be a positive integer";
				
				double arg1 = Double.parseDouble(input[1]);
				if (arg1 % 1 != 0 || (int) arg1 <= 0) {
					throw new NumberFormatException();
				}
				errorMessage = "Run Failed: node storage size must be an integer";
				
				double arg2 = Double.parseDouble(input[2]);
				if (arg2 % 1 != 0) {
					throw new NumberFormatException();
				} else if (arg2 < 0) {
					System.out.println("Running with speed-based throttling...");
					Board.speedThrottle = true;
					new Board(Integer.valueOf(input[0])).play(Long.valueOf(input[1]));
					break;
				} else {
					System.out.println("Running with node storage size of "+Integer.valueOf(input[2])+".");
					new Board(Integer.valueOf(input[0])).play(Long.valueOf(input[1]), (int)arg2);
					break;
				}
			} catch (NumberFormatException e) {
				System.out.println(errorMessage);
				continue;
			}
		}
		userInput.close();
	}
	/*/
	public static void main(String[] args) {
		if (args.length != 3) {
			System.out.println("Run program with arguments [BOARD_SIZE] [GAME_SPEED] [NODE STORAGE SIZE], without brackets.");
			return;
		}
		String errorMessage = "Run Failed: board size must be a positive even integer.";
		try {
			double arg0 = Double.parseDouble(args[0]);
			if (arg0 % 2 != 0 || (int) arg0 <= 0) {
				throw new NumberFormatException();
			}
			errorMessage = "Run Failed: game speed must be a positive integer.";
			
			double arg1 = Double.parseDouble(args[1]);
			if (arg1 % 1 != 0 || (int) arg1 <= 0) {
				throw new NumberFormatException();
			}
			errorMessage = "Run Failed: node storage size must be an integer.";
			
			double arg2 = Double.parseDouble(args[2]);
			if (arg2 % 1 != 0) {
				throw new NumberFormatException();
			} else if (arg2 < 0) {
				System.out.println("Running with speed-based throttling...");
				Board.speedThrottle = true;
				new Board(Integer.valueOf(args[0])).play(Long.valueOf(args[1]));
				return;
			} else {
				System.out.println("Running with node storage size of "+Integer.valueOf(args[2])+".");
				new Board(Integer.valueOf(args[0])).play(Long.valueOf(args[1]), (int)arg2);
				return;
			}
		} catch (NumberFormatException e) {
			System.out.println(errorMessage);
			return;
		}
	}
	//*/

}
