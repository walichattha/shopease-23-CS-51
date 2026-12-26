package pk.edu.nfciet.shopease;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.Exclude;

import java.io.Serializable;

public class PickupPoint implements Serializable {
    @DocumentId
    public String id;
    public String name;
    public String address;
    public double lat;
    public double lng;

    @Exclude
    public double distance = -1;

    public PickupPoint() {}

    public PickupPoint(String id, String name, String address, double lat, double lng) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.lat = lat;
        this.lng = lng;
    }
}
