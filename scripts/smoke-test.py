"""End-to-end checks against the actual Compose services; never prints access tokens."""
import json, os, subprocess, urllib.request, urllib.error
from pathlib import Path
BASE=os.environ.get("SEED_BASE_URL","http://localhost:8088").rstrip("/")
RESULTS=[]
def call(method,path,body=None,token=None):
    headers={"Content-Type":"application/json","X-Request-Id":"smoke-e2e"}
    if token:headers["Authorization"]="Bearer "+token
    req=urllib.request.Request(BASE+path,data=None if body is None else json.dumps(body).encode(),headers=headers,method=method)
    try:
        with urllib.request.urlopen(req,timeout=30) as r:
            data=r.read();return r.status,json.loads(data) if data else None,dict(r.headers)
    except urllib.error.HTTPError as e:
        data=e.read();return e.code,json.loads(data) if data else None,dict(e.headers)
def snapshot():
    sql="SELECT (SELECT COUNT(*) FROM orders),(SELECT COUNT(*) FROM order_items),(SELECT COUNT(*) FROM order_audit)"
    command=["docker","compose","exec","-T","order-db","sh","-c",'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N -u "$MYSQL_USER" "$MYSQL_DATABASE" -e "'+sql+'"']
    return [int(n) for n in subprocess.check_output(command,text=True).strip().split()]
def check(name,expected,method,path,body=None,token=None,unchanged=True):
    before=snapshot();status,data,headers=call(method,path,body,token);after=snapshot()
    assert status==expected,(name,status,data)
    if unchanged:assert before==after,(name,before,after)
    RESULTS.append({"test":name,"status":status,"expected":expected,"database_before":before,"database_after":after,"passed":True})
    return data,headers
def login(name):
    status,data,_=call("POST","/api/v1/auth/login",{"identifier":name,"password":"ClaveSegura2026!"})
    assert status==200,(name,status);return data["accessToken"]
def main():
    a=login("mgomez");b=login("cvega");admin=login("jperez")
    status,products,_=call("GET","/api/v1/products/?limit=100",token=a);assert status==200
    product=next(p for p in products if p["sku"]=="PROD-002")
    payload={"items":[{"productId":product["id"],"quantity":2}],"observations":"SMOKE-E2E"}
    order,headers=check("real_services_create",201,"POST","/api/v1/orders",payload,a,False)
    assert float(order["total"])==51.8;assert headers.get("X-Request-Id")=="smoke-e2e"
    check("owner_reads",200,"GET","/api/v1/orders/"+order["id"],token=a)
    check("other_owner_denied",404,"GET","/api/v1/orders/"+order["id"],token=b)
    check("admin_reads",200,"GET","/api/v1/orders/"+order["id"],token=admin)
    check("missing_credentials",401,"POST","/api/v1/orders",payload)
    parts=a.split(".");parts[2]=("A" if parts[2][0]!="A" else "B")+parts[2][1:]
    check("real_jwt_signature_rejected",401,"POST","/api/v1/orders",payload,".".join(parts))
    check("admin_create_denied",403,"POST","/api/v1/orders",payload,admin)
    check("invalid_quantity",400,"POST","/api/v1/orders",{"items":[{"productId":product["id"],"quantity":0}]},a)
    check("client_price_rejected",400,"POST","/api/v1/orders",{"items":[{"productId":product["id"],"quantity":1,"unitPrice":0.01}]},a)
    check("missing_product_rejected",422,"POST","/api/v1/orders",{"items":[{"productId":"ffffffff-ffff-4fff-8fff-ffffffffffff","quantity":1}]},a)
    own,_=check("list_own_only",200,"GET","/api/v1/orders?size=50",token=b)
    assert all(o["userId"]!=order["userId"] for o in own["content"])
    status,_,_=call("POST","/api/v1/auth/logout",token=b);assert status==204
    check("real_revoked_session",401,"GET","/api/v1/orders",token=b)
    out=Path(os.environ.get("SMOKE_EVIDENCE_PATH","DocumentacionExamenPilaguanoAndrade/evidencias/smoke-e2e.json"))
    out.write_text(json.dumps({"base_url":BASE,"passed":len(RESULTS),"checks":RESULTS},indent=2),encoding="utf-8")
    print(json.dumps({"passed":len(RESULTS),"failed":0,"evidence":str(out)}))
if __name__=="__main__":main()
