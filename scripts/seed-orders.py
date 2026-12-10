"""Coherent order seed: resolves real users/products through protected service APIs."""
import json, os, urllib.request
BASE=os.environ.get("SEED_BASE_URL","http://localhost:8088").rstrip("/")
def call(method,path,body=None,token=None):
    headers={"Content-Type":"application/json", "X-Request-Id":"seed-orders"}
    if token: headers["Authorization"]="Bearer "+token
    request=urllib.request.Request(BASE+path,data=None if body is None else json.dumps(body).encode(),headers=headers,method=method)
    with urllib.request.urlopen(request,timeout=30) as response:return json.load(response)
def main():
    session=call("POST","/api/v1/auth/login",{"identifier":"mgomez","password":"ClaveSegura2026!"})
    token=session["accessToken"]
    products=call("GET","/api/v1/products/?limit=100",token=token)
    product=next(p for p in products if p["sku"]=="PROD-002")
    existing=call("GET","/api/v1/orders?size=50",token=token)["content"]
    if any(o.get("observations")=="SEED-EXAMEN-P2" for o in existing):
        print("Seed de orden ya presente; no se duplica.");return
    order=call("POST","/api/v1/orders",{"observations":"SEED-EXAMEN-P2","items":[{"productId":product["id"],"quantity":2}]},token)
    print(json.dumps({"seed":"ok","orderId":order["id"],"total":order["total"],"items":len(order["items"])},ensure_ascii=False))
if __name__=="__main__":main()
