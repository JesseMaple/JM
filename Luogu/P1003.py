n:int=int(input())

a,b,g,k=[],[],[],[]

for _ in range(n):
    ai,bi,gi,ki=map(int,input().split())
    a.append(ai)
    b.append(bi)
    g.append(gi)
    k.append(ki)
    
x,y=map(int,input().split())

for i in range(n-1,-1,-1):
    if a[i]<=x<=a[i]+g[i] and b[i]<=y<=b[i]+k[i]:
        print(i+1)
        break
        
else:
    print(-1)