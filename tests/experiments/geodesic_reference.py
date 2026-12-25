"""Reference distances for the backend distance test (WT-17, EXP-1).

Uses geographiclib 2.1 (geodesics on the WGS84 ellipsoid), independent of the backend formula.
Run: pip install geographiclib==2.1
     python tests/experiments/geodesic_reference.py > src/backend/src/test/resources/geodesic-reference.csv
"""
from geographiclib.geodesic import Geodesic

BASES = [(51.09, 71.418), (43.238, 76.945)]  # arbitrary points in Astana and Almaty
DISTANCES = [10, 25, 50, 100, 200, 500]
AZIMUTHS = [0, 45, 90, 200, 290]

print("lat1,lon1,lat2,lon2,meters")
for lat, lon in BASES:
    for distance in DISTANCES:
        for azimuth in AZIMUTHS:
            end = Geodesic.WGS84.Direct(lat, lon, azimuth, distance)
            lat2, lon2 = round(end["lat2"], 9), round(end["lon2"], 9)
            meters = Geodesic.WGS84.Inverse(lat, lon, lat2, lon2)["s12"]
            print(f"{lat},{lon},{lat2:.9f},{lon2:.9f},{meters:.6f}")
