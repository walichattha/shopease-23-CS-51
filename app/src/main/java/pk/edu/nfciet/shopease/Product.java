package pk.edu.nfciet.shopease;
import com.google.firebase.firestore.DocumentId;

public class Product {
    @DocumentId public String id;   // filled with the document ID
    public String title, description, category, imageUrl;
    public long price, stock;

    public Product() { }            // required by Firestore
}