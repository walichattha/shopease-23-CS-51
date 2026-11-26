package pk.edu.nfciet.shopease;
import com.google.firebase.firestore.DocumentId;

public class CartItem {
    @DocumentId public String id;   // the product ID
    public String title, imageUrl;
    public long price, quantity;

    public CartItem() { }
}