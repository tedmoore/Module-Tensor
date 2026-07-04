OSCSendingBay : StateSaver {
	var win, toVDMX, toProcessing,numSlots = 10, textFields, sliders, runInBackgroundMode = false;

	init {
		arg runInBackgroundMode_;
		var st;
		runInBackgroundMode = runInBackgroundMode_ ? false;

		// processing
		toProcessing = NetAddr.new("10.0.0.1",12000);
		// vdmx5
		toVDMX = NetAddr.new("10.0.0.1",8000);

		win = Window("OSC Sending Bay",Rect(400,400,280,224));
		win.view.decorator_(FlowLayout(win.bounds));

		// THIS DISPLAYS...BUTTONS, BUT IT ALSO TAKES
		// THE FOCUS OFF THE TEXT FIELD WHENEVER YOU HIT ENTER ON THE TEXT FIELD
		st = StaticText(win,Rect(0,0,100,20)).string_("BUTTONS:");
		win.view.decorator.nextLine;
		textFields = numSlots.collect({
			arg i;
			var tf;
			tf = TextField(win,Rect(0,0,200,20));
			tf.action_({st.focus(true)});
			Button(win,Rect(0,0,40,20))
			.states_([[i]])
			.action_({
				arg b;
				this.sendMsg(tf.value,1.0);
			})
			.addButtonAssign(
				"/oscSendingBay/"++i,
				Rect(0,0,20,20),
				this,
				win
			);
			win.view.decorator.nextLine;

			tf;
		});
		StaticText(win,Rect(0,0,100,20)).string_("SLIDERS:");
		win.view.decorator.nextLine;
		textFields = textFields ++ numSlots.collect({
			arg i;
			var tf, slider;
			tf = TextField(win,Rect(0,0,260,20));
			tf.action_({st.focus(true)});

			win.view.decorator.nextLine;

			slider = EZSlider(win,Rect(0,0,260,20),"sl"++i,ControlSpec(0,1),{
				arg sl;
				this.sendMsg(tf.value,sl.value);
			},0);
			slider.addHandleAssign(
				"/oscSendingBay/sl"++i,
				slider.controlSpec,
				Rect(0,0,20,20),
				this,
				win,
				SynthParamTarget()
			);
			tf;
		});

		if(runInBackgroundMode.not,{
			win.front;
		});
	}

	sendMsg {
		arg addr, val;

		toProcessing.sendMsg(addr,val);
		toVDMX.sendMsg(addr,val);
	}

	save {
		var saves = Dictionary.new;
		textFields.do({
			arg tf, i;
			saves.put((\tf++i.asSymbol).asSymbol,tf.value);
		});
		^saves;
	}

	load {
		arg d;
		textFields.do({
			arg tf, i;
			tf.string_(d.at((\tf++i.asSymbol).asSymbol));
		});
	}
}