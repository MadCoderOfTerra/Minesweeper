import java.awt.*;
import java.util.ArrayList;
import java.util.Random;

public class Grid_ {
    public int x, y;
    public int[][] grid;
    public int[][] bomb_matrix;
    public int[][] number_matrix;
    public int Rows;
    public int Columns;
    public int CellSize;

    // -1 (mysterious hihi)
    //  0 BOMBBBBBBBB
    //  1 red flag boys the players think there's a tsar bomba
    //  2 Revealed to be Nothing empty

    public Color[] ColorToChoose={Color.GRAY,Color.BLACK,Color.RED,Color.LIGHT_GRAY};

    public Grid_(int GameCanvasWidth, int GameCanvasHeight, int w, int h) {
        grid = new int[h][w];
        bomb_matrix = new int[h][w];
        number_matrix = new int[h][w];
        insert_bombs(w,h,(w+h)/4);

        Columns = grid[0].length;
        Rows = grid.length;

        CellSize = GameCanvasHeight / 30;
        for(int i=0;i<Rows;i++){
            for(int j=0;j<Columns;j++){
                grid[i][j] = -1;
            }
        }
        x = GameCanvasWidth/2 - CellSize * (Columns/2);
        y = GameCanvasHeight/2 - CellSize * (Rows/2);
    }

    public void insert_bombs(int w, int h, int amount){
        Random rand = new Random();

        for(int i=0;i<h;i++){
            for(int j=0;j<w;j++){
                bomb_matrix[i][j] = 0;
                number_matrix[i][j] = 0;
            }
        }

        for(int i=0;i<amount;i++){
            int x = rand.nextInt(h);
            int y = rand.nextInt(w);
            if(bomb_matrix[x][y]==1)i--;
            else {
                bomb_matrix[x][y] = 1;
            }
        }

        int[] dx = new int[]{-1, 0, 1,-1, 1,-1, 0, 1};
        int[] dy = new int[]{-1,-1,-1, 0, 0, 1, 1, 1};

        for(int i=0;i<h;i++){
            for(int j=0;j<w;j++){
                if(bomb_matrix[i][j]==1){
                    for(int e = 0; e < 8; e++){
                        if(i+dx[e] < 0 || i+dx[e] >= h || j+dy[e] < 0 || j+dy[e] >= w || bomb_matrix[i+dx[e]][j+dy[e]]==1)continue;
                        number_matrix[i+dx[e]][j+dy[e]]++;
                    }
                }
            }
        }
    }



    public boolean click(int mouseX,int mouseY,boolean left){
        if(mouseX<x || mouseY<y){
            return false;
        }
        int row = (mouseY-y)/CellSize;
        int col = (mouseX-x)/CellSize;
        if(row>=Rows || col>=Columns){
            return false;
        }
        if(left && grid[row][col]==-1){
            grid[row][col]=2;
            return bomb_matrix[row][col]==1;
        }
        if(!left && grid[row][col]!=2){
            grid[row][col]*=-1;
        }
        return false;
    }

    public void Draw(Graphics g, int w, int h){
        drawBackground(g);
        for(int i = 0; i < Rows; i++){
            for(int j = 0;j < Columns; j++){
                drawSquare(g,ColorToChoose[grid[i][j]+1],x + j*CellSize, y + i*CellSize);
                if(grid[i][j]==2){
                    g.setColor(Color.BLACK);
                    if(bomb_matrix[i][j]==1){
                        g.fillOval(x+j*CellSize+CellSize/4,y+i*CellSize+CellSize/4,CellSize/2,CellSize/2);
                    }else if(number_matrix[i][j]>0){
                        g.setFont(new Font("Monospaced",Font.BOLD,CellSize*2/3));
                        g.drawString(""+number_matrix[i][j],x+j*CellSize+CellSize/3,y+i*CellSize+CellSize*3/4);
                    }
                }
            }
        }
    }

    private void drawSquare(Graphics g, Color color, int x, int y) {
        g.setColor(color);
        g.fillRect(x, y, CellSize, CellSize);
        g.setColor(Color.black);
        g.drawRect(x, y, CellSize, CellSize);
    }

    private void drawBackground(Graphics g){
        g.setColor(Color.BLACK);
        g.fillRect(x - 4, y - 4, (CellSize * Columns) + 8, (CellSize * Rows) + 8);
        for (int r = 0; r < Rows; r++) {
            for (int c = 0; c < Columns; c++) {
                int cellX = x + (c * CellSize);
                int cellY = y + (r * CellSize);
                g.setColor(new Color(60, 60, 60)); 
                g.fillRect(cellX, cellY, CellSize, CellSize);
                g.setColor(new Color(20, 20, 20)); 
                g.fillRect(cellX + 2, cellY + 2, CellSize - 2, CellSize - 2);
                g.setColor(new Color(40, 40, 40)); 
                g.fillRect(cellX + 2, cellY + 2, CellSize - 4, CellSize - 4);
                g.setColor(Color.BLACK);
                g.drawRect(cellX, cellY, CellSize, CellSize);
            }
        }
    }
}