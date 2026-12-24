package randomthings;

import java.util.*;

public class TheBasicLogic {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        Random rand = new Random();

        int n = scanner.nextInt();
        int m = scanner.nextInt();
        int k = scanner.nextInt();

        int[][] matrix = new int[n][m];
        int[][] matrix2 = new int[n][m];

        for(int i=0;i<n;i++){
            for(int j=0;j<m;j++){
                matrix[i][j] = 0;
                matrix2[i][j] = 0;
            }
        }

        for(int i=0;i<k;i++){
            int x = rand.nextInt(n);
            int y = rand.nextInt(m);
            if(matrix[x][y]==1)i--;
            else {
                matrix[x][y] = 1;
            }
        }

        int[] dx = new int[]{-1, 0, 1,-1, 1,-1, 0, 1};
        int[] dy = new int[]{-1,-1,-1, 0, 0, 1, 1, 1};

        for(int i=0;i<n;i++){
            for(int j=0;j<m;j++){
                if(matrix[i][j]==1){
                    for(int e = 0; e < 8; e++){
                        if(i+dx[e] < 0 || i+dx[e] >= n || j+dy[e] < 0 || j+dy[e] >= m || matrix[i+dx[e]][j+dy[e]]==1)continue;
                        matrix2[i+dx[e]][j+dy[e]]++;
                    }
                }
            }
        }


        for(int i=0;i<n;i++){
            for(int j=0;j<m;j++){
                if(matrix2[i][j]==0)System.out.print("* ");
                else System.out.print(matrix2[i][j] + " ");
            }
            System.out.print("\n");
        }



    }
}